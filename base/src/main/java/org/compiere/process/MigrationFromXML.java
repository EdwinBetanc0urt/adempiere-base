package org.compiere.process;

import org.adempiere.exceptions.AdempiereException;
import org.apache.commons.io.FileUtils;
import org.compiere.model.MMigration;
import org.compiere.model.MSysConfig;
import org.compiere.util.Ini;
import org.compiere.util.Msg;
import org.compiere.util.TimeUtil;
import org.compiere.util.Trx;
import org.eevolution.services.dsl.ProcessBuilder;
import org.solop.migration.util.IMigrationManagement;
import org.solop.migration.util.MigrationFactory;
import org.solop.migration.util.MigrationFinder;
import org.solop.migration.util.MigrationRepair;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.sql.Timestamp;
import java.util.*;
import java.util.logging.Level;

// This process is called from the Application Dictionary Menu to load Migrations from XML files.
// It is also called from the MigrationLoader which is called by RUN_MigrateXML.
public class MigrationFromXML extends MigrationFromXMLAbstract {
	private final DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
	private final Map<String, Integer> migrationsToApply = new HashMap<>();
	private final MigrationFactory migrationFactory = MigrationFactory.newInstance();
	private MigrationFinder finder;
	private IMigrationManagement importer;

	@Override
	protected String doIt() throws Exception {
		if (Ini.isPropertyBool(Ini.P_LOGMIGRATIONSCRIPT)) {
			addLog( Msg.getMsg(getCtx(), "LogMigrationScriptFlagIsSetMessage"));
			return "@Error@" + Msg.getMsg(getCtx(), "LogMigrationScriptFlagIsSet");
		}
		String format = MSysConfig.getValue("MIGRATION_DEFAULT_FORMAT", MigrationFactory.FORMAT_XML);
		finder = MigrationFinder.newInstance();
		importer = migrationFactory.getMigrationManagerByFormat(format);
		if(importer == null) {
			throw new AdempiereException("Unsupported format: " + format);
		}
		long startTime = System.currentTimeMillis();
		List<File> migrations = loadFiles();
		long loadElapsed = System.currentTimeMillis() - startTime;
		log.info("Load Files -> Time elapsed: " + TimeUtil.formatElapsed(loadElapsed));
		//	The importer skips any migration already registered (Name + SeqNo + EntityType + ReleaseNo), whatever its
		//	status, so a failed migration would never take a corrected XML. When applying, the registered migrations of
		//	the files that are not applied (failed, pending) or that miss steps of their XML (incomplete) are repaired
		//	from the current XML, before and after the import, as the migrator (adempiere-migrate-xml) does
		//	TODO: allow choosing what is repaired with process parameters (Yes-No or list parameters for the kinds:
		//	failed, pending, incomplete, empty, changed, and their age new / old, plus the empty mode fill / reapply),
		//	as REPAIR_MIGRATIONS and REPAIR_EMPTY_MODE of the migrator. For now always MigrationRepair.DEFAULT_KINDS
		Map<String, Element> xmlMigrations = isApply() ? MigrationRepair.loadXmlMigrations(migrations) : Map.of();
		Set<String> releases = MigrationRepair.getReleases(xmlMigrations, null);
		MigrationRepair repair = MigrationRepair.newDefault(new Timestamp(startTime), null);
		//	One attempt per migration and run: what fails is not retried after the import
		Set<String> attempted = new HashSet<>();
		if (isApply() && !xmlMigrations.isEmpty()) {
			//	The XML inserts of UUID columns must find their (table, UUID) free
			MigrationRepair.removeGeneratedUuidColumns(xmlMigrations);
			repair.repair(releases, xmlMigrations, false, true, attempted);
		}
		long importStartTime = System.currentTimeMillis();
		List<Integer> migrationsIds = importMigration(migrations);
		long importElapsed = System.currentTimeMillis() - importStartTime;
		log.info("Saving Migrations -> Time elapsed: " + TimeUtil.formatElapsed(importElapsed));
		long applyStartTime = System.currentTimeMillis();
		applyMigrations(migrationsIds);
		long applyElapsed = System.currentTimeMillis() - applyStartTime;
		log.info("Apply Migrations -> Time elapsed: " + TimeUtil.formatElapsed(applyElapsed));
		List<String> pending = new ArrayList<>();
		if (isApply() && !xmlMigrations.isEmpty()) {
			//	The importer loads files in parallel and swallows the error of a single step, leaving it without
			//	table/data: repair what is still not applied (failed now or broken by the import)
			pending = repair.repair(releases, xmlMigrations, true, true, attempted);
			pending.forEach(migration -> {
				log.log(Level.SEVERE, "Not applied after repair: " + migration);
				addLog("Not applied after repair: " + migration);
			});
		}
		long elapsed = System.currentTimeMillis() - startTime;
		log.info("Total Time elapsed: " + TimeUtil.formatElapsed(elapsed));
		if (!pending.isEmpty()) {
			return "Import complete, not applied after repair: " + pending.size();
		}
		return "Import complete";
	}

	public List<Integer> importMigration(List<File> migrations) {
		return importer.importMigration(migrations, finder, get_TrxName());
	}

	private void applyMigrations(List<Integer> migrationsIds) {
		if(!isApply()) {
			return;
		}
		migrationsIds.forEach(migrationId -> {
			Trx.run(transactionName -> {
				try {
					applyMigration(getCtx(), migrationId, transactionName);
				} catch (Exception e) {
					if (!isForce()) {
						throw new AdempiereException(e);
					} else {
						log.log(Level.SEVERE, e.getLocalizedMessage());
					}
				}
			});
		});
	}

	public Comparator<File> fileComparator = new Comparator<File>() {
		// Note - Not locale sensitive.
	    public int compare(File f1, File f2) {
	        return f1.getAbsolutePath().compareToIgnoreCase(f2.getAbsolutePath());
	    }
	};
		
	/**
	 * Load the XML migration file or files.  
	 */
	private List<File> loadFiles() {
		List<File> migrationFiles = new ArrayList<File>();
		File file = new File(getFilePathOrName());
		try {
			if(!file.exists()) {
				log.log(Level.WARNING, "No file or directory found");
				return migrationFiles;
			} else if(file.isDirectory()) {
				log.log(Level.CONFIG, "Processing migration files in directory: " + file.getAbsolutePath() );
				// Recursively find files
				migrationFiles = (List<File>) FileUtils.listFiles(file, new String[]{importer.getExtension(), importer.getExtension().toLowerCase()}, true);
				migrationFiles.sort(fileComparator);
			} else {
				if(!file.getAbsolutePath().toLowerCase().endsWith(importer.getExtension())) {
					throw new AdempiereException("Invalid Extension, only is allowed " + importer.getExtension());
				}
				log.log(Level.CONFIG, "Processing migration file: " + file.getAbsolutePath());
				migrationFiles.add(file);
			}
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage());
			if (!isForce() || migrationFiles.isEmpty()) {
				throw new AdempiereException("Loading Migration from XML failed.", e);
			}
		}
		return migrationFiles;
	}

	private void applyMigration(Properties ctx  , int migrationId, String trxName) throws AdempiereException {
		ProcessInfo processInfo = ProcessBuilder.create(ctx)
				.process(MigrationApply.getProcessId())
				.withTitle("Apply migration")
				.withRecordId(MMigration.Table_ID , migrationId)
				.withParameter("FailOnError",true)
				.withParameter(ISFORCE, isForce())
				.execute(trxName);

		log.log(Level.INFO, "Process=" + processInfo.getTitle() + " Error="+processInfo.isError() + " Summary=" + processInfo.getSummary());
		if (processInfo.isError()) {
			throw new AdempiereException(processInfo.getSummary());
		}
	}
}