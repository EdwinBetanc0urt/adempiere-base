/************************************************************************************
 * Copyright (C) 2012-2023 E.R.P. Consultores y Asociados, C.A.                     *
 * This program is free software: you can redistribute it and/or modify             *
 * it under the terms of the GNU General Public License as published by             *
 * the Free Software Foundation, either version 2 of the License, or                *
 * (at your option) any later version.                                              *
 * This program is distributed in the hope that it will be useful,                  *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of                   *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the                     *
 * GNU General Public License for more details.                                     *
 * You should have received a copy of the GNU General Public License                *
 * along with this program. If not, see <https://www.gnu.org/licenses/>.            *
 ************************************************************************************/
package org.spin.eca62.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MClientInfo;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Util;
import org.spin.eca62.support.IS3;
import org.spin.eca62.support.ResourceMetadata;
import org.spin.model.MADAppRegistration;
import org.spin.util.support.AppSupportHandler;
import org.spin.util.support.IAppSupport;

/**
 * Resolves the value of a file field (File Name, File Path, File Path or Name)
 * to a file on the local disk of the server, so that processes that expect a
 * local path (e.g. Pack In) can use files uploaded by the front-end.
 * <p>
 * The front-end uploads the file to the temporary container of the session
 * (<code>&lt;client&gt;/user/&lt;user&gt;/resource/tmp/&lt;file name&gt;</code>) and
 * stores only the file name as the value. The storage key is always rebuilt
 * from the session context (client and user), never from the received value,
 * so a user can only reach their own temporary files.
 * <p>
 * If the value is an existing local file (absolute or relative path) it is
 * returned as is, so other clients that store a server path (e.g. ZK UI) and
 * installations that do not use the storage keep working. Values that come from
 * remote clients must use {@link #withoutLocalFiles()}.
 * <p>
 * Downloaded files live in a temporary directory that is deleted on
 * {@link #close()}:
 * <pre>
 * try (ResourceFileResolver resolver = ResourceFileResolver.newInstance()) {
 *     File file = resolver.toLocalFile(value);
 *     ...
 * }
 * </pre>
 */
public class ResourceFileResolver implements AutoCloseable {

	private static final CLogger log = CLogger.getCLogger(ResourceFileResolver.class);

	/** Container (folder) where the front-end uploads temporary files */
	public static final String TEMPORARY_CONTAINER_ID = "tmp";
	/** Maximum size of a downloaded file: 1 GiB */
	public static final long MAX_FILE_SIZE = 1024L * 1024L * 1024L;

	private Path temporaryDirectory;
	/** Allow to use files of the local disk of the server */
	private boolean isLocalFilesAllowed = true;

	public static ResourceFileResolver newInstance() {
		return new ResourceFileResolver();
	}

	/**
	 * Resolve only files of the file storage, never a path of the server disk.
	 * Use it when the value comes from a remote client (e.g. gRPC), so it can not
	 * point to arbitrary files of the server.
	 * @return this resolver
	 */
	public ResourceFileResolver withoutLocalFiles() {
		this.isLocalFilesAllowed = false;
		return this;
	}

	/**
	 * Get the file name from a value that can be a name, a relative reference or a path.
	 * Only the last segment is kept, so the value can never point outside of the
	 * temporary container.
	 * @param value
	 * @return file name, or null if the value does not contain a valid name
	 */
	public static String getFileName(String value) {
		if (Util.isEmpty(value, true)) {
			return null;
		}
		String name = value.trim().replace('\\', '/');
		int index = name.lastIndexOf('/');
		if (index >= 0) {
			name = name.substring(index + 1);
		}
		if (Util.isEmpty(name, true) || name.equals(".") || name.equals("..")) {
			return null;
		}
		return name;
	}

	/**
	 * Get a local file for the value of a file field.
	 * @param value file name, storage reference or local path
	 * @return local file, or null if the value is empty
	 * @throws AdempiereException if the file does not exist in the storage or locally
	 */
	public File toLocalFile(String value) {
		if (Util.isEmpty(value, true)) {
			return null;
		}
		//	An existing local file always wins (absolute or relative path), this
		//	keeps the previous behavior for other clients that store a server path
		File localFile = new File(value.trim());
		if (isLocalFilesAllowed && localFile.isFile()) {
			return localFile;
		}

		String fileName = getFileName(value);
		if (fileName == null) {
			throw new AdempiereException("@FileName@ @Invalid@: " + value);
		}

		try {
			IS3 fileHandler = getFileHandler();
			if (fileHandler == null) {
				if (isLocalFilesAllowed && localFile.isFile()) {
					return localFile;
				}
				if (!isLocalFilesAllowed) {
					throw new AdempiereException("@FileHandler_ID@ @NotFound@. @SeeClientInfoConfig@");
				}
				throw new AdempiereException("@FileName@ @NotFound@: " + value);
			}

			ResourceMetadata resourceMetadata = ResourceMetadata.newInstance()
				.withClientId(Env.getAD_Client_ID(Env.getCtx()))
				.withUserId(Env.getAD_User_ID(Env.getCtx()))
				.withContainerType(ResourceMetadata.ContainerType.RESOURCE)
				.withContainerId(TEMPORARY_CONTAINER_ID)
				.withName(fileName)
			;
			if (!fileHandler.exists(resourceMetadata)) {
				if (isLocalFilesAllowed && localFile.isFile()) {
					return localFile;
				}
				throw new AdempiereException("@FileName@ @NotFound@: " + fileName);
			}
			return download(fileHandler, resourceMetadata, fileName);
		} catch (AdempiereException e) {
			throw e;
		} catch (Exception e) {
			throw new AdempiereException(e);
		}
	}

	private File download(IS3 fileHandler, ResourceMetadata resourceMetadata, String fileName) throws Exception {
		if (temporaryDirectory == null) {
			temporaryDirectory = Files.createTempDirectory("adempiere-resource-");
		}
		Path target = temporaryDirectory.resolve(ResourceMetadata.getValidFileName(fileName));
		try (InputStream input = fileHandler.getResource(resourceMetadata)) {
			if (input == null) {
				throw new AdempiereException("@FileName@ @NotFound@: " + fileName);
			}
			try (OutputStream output = Files.newOutputStream(target)) {
				byte[] buffer = new byte[8192];
				long total = 0;
				int read;
				while ((read = input.read(buffer)) != -1) {
					total += read;
					if (total > MAX_FILE_SIZE) {
						throw new AdempiereException("@FileName@ @MaxSize@: " + MAX_FILE_SIZE);
					}
					output.write(buffer, 0, read);
				}
			}
		}
		return target.toFile();
	}

	/**
	 * Get the file handler (S3) configured on Client Info
	 * @return null if the client has no storage configured
	 */
	private IS3 getFileHandler() throws Exception {
		MClientInfo clientInfo = MClientInfo.get(Env.getCtx());
		if (clientInfo == null || clientInfo.getFileHandler_ID() <= 0) {
			return null;
		}
		MADAppRegistration connector = MADAppRegistration.getById(Env.getCtx(), clientInfo.getFileHandler_ID(), null);
		if (connector == null || connector.getAD_AppRegistration_ID() <= 0) {
			return null;
		}
		IAppSupport supportedApi = AppSupportHandler.getInstance().getAppSupport(connector);
		if (supportedApi == null || !IS3.class.isAssignableFrom(supportedApi.getClass())) {
			return null;
		}
		return (IS3) supportedApi;
	}

	/**
	 * Delete the downloaded files
	 */
	@Override
	public void close() {
		if (temporaryDirectory == null) {
			return;
		}
		try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
			paths.sorted(Comparator.reverseOrder()).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException e) {
					log.warning("Temporary file not deleted: " + path + " " + e.getMessage());
				}
			});
		} catch (IOException e) {
			log.warning("Temporary directory not deleted: " + temporaryDirectory + " " + e.getMessage());
		} finally {
			temporaryDirectory = null;
		}
	}
}
