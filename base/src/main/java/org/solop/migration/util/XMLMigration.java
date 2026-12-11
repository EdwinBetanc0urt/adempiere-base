/**
 * 
 */
package org.solop.migration.util;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MMigration;
import org.compiere.model.MMigrationData;
import org.compiere.model.MMigrationStep;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.spin.util.XMLUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.File;
import java.io.FileWriter;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 *    @author Yamel Senih, yamel.senih@solopsoftware.com, Solop <a href="http://www.solopsoftware.com">solopsoftware.com</a>
 */
public class XMLMigration implements IMigrationManagement {

	private final DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
	private final CLogger log = CLogger.getCLogger(this.getClass());
	/**	The factory is not thread safe and files are loaded in parallel: one builder per thread, created from the
	 * 	configured factory (namespaces, whitespace, secure features) only while holding its lock	*/
	private final ThreadLocal<DocumentBuilder> documentBuilder = ThreadLocal.withInitial(() -> {
		synchronized (dbf) {
			try {
				return dbf.newDocumentBuilder();
			} catch (Exception e) {
				throw new AdempiereException(e);
			}
		}
	});

	public XMLMigration() {
		dbf.setNamespaceAware(true);
		dbf.setIgnoringElementContentWhitespace(true);
		try {
			XMLUtils.setDefaultFeatures(dbf);
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage());
		}
	}

	public void exportMigration(Properties context, int migrationId, String fileName, String transactionName) {
		MMigration migration = new MMigration(context, migrationId, transactionName);
		try {
			Document document = null;
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			DocumentBuilder builder = factory.newDocumentBuilder();
			document = builder.newDocument();
			Element root = document.createElement("Migrations");
			document.appendChild(root);
			root.appendChild(migration.toXmlNode(document));
			//set up a transformer
			TransformerFactory transformer = TransformerFactory.newInstance();
			transformer.setAttribute("indent-number", 2);
			Transformer trans;
			trans = transformer.newTransformer();
			trans.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
			trans.setOutputProperty(OutputKeys.INDENT, "yes");
			trans.setOutputProperty(OutputKeys.STANDALONE, "yes");
			FileWriter fw = new FileWriter(fileName);
			StreamResult result = new StreamResult(fw);
			DOMSource source = new DOMSource(document);
			trans.transform(source, result);
			fw.close();
		} catch (Exception e) {
			log.severe(e.getLocalizedMessage());
			throw new AdempiereException(e);
		}
	}

	@Override
	public String getExtension() {
		return "xml";
	}

	/**
	 * Import the migrations of the XML files (loaded in parallel)
	 * @param files files to import, in the order the migrations must be applied
	 * @param finder finder of the migrations already registered
	 * @param transactionName not used: each file is saved in its own transaction
	 * @return id of each imported migration, in the order of the files (the already registered ones are not included)
	 */
	@Override
	public List<Integer> importMigration(List<File> files, MigrationFinder finder, String transactionName) {
		if(files == null || files.isEmpty()) {
			return List.of();
		}
		//	Files are loaded in parallel: the map must be thread safe or entries are lost
		Map<String, Integer> migrationsToApply = new ConcurrentHashMap<>();
		long start = System.currentTimeMillis();
		files.parallelStream().forEach(file ->{
			try {
				int migrationId = loadFile(file, finder);
				if(migrationId > 0) {
					migrationsToApply.put(file.getAbsolutePath(), migrationId);
				}
			} catch (Exception e) {
				log.log(Level.SEVERE, "Error loading " + file + ": " + e.getLocalizedMessage(), e);
			}
		});
		//	Measure of the import: compare it between versions on the same database
		log.log(Level.INFO, "Imported migrations=" + migrationsToApply.size() + " files=" + files.size()
				+ " threads=" + java.util.concurrent.ForkJoinPool.getCommonPoolParallelism()
				+ " elapsed=" + (System.currentTimeMillis() - start) + "ms");
		//	Applied in the order of the list received, not of the path: the caller sorts the files (by name, folder
		//	or SeqNo) and may give a corrected copy (errata) from a temporary folder in the place of the original file.
		//	Sorting by path again would move those copies to the end of the release (or to the start), out of their order
		return files.stream()
				.map(file -> migrationsToApply.get(file.getAbsolutePath()))
				.filter(migrationId -> migrationId != null)
				//	The same file given twice is applied once
				.distinct()
				.collect(Collectors.toList());
	}

	private int loadFile(File file, MigrationFinder finder) {
		AtomicInteger migrationReferenceId = new AtomicInteger(-1);
		try {
			if (!file.exists() || !file.getName().endsWith(".xml") || file.getName().equals("build.xml")) {
				return -1;
			}
			log.log(Level.CONFIG, "Loading file: " + file);
			DocumentBuilder builder = documentBuilder.get();
			builder.reset();
			Document doc = builder.parse(file);
			NodeList migrations = doc.getDocumentElement().getElementsByTagName("Migration");
			if(migrations.getLength() > 0) {
				Element element = (Element) migrations.item(0);
				Properties ctx = Env.getCtx();
				try {
					//	The migration, its steps and their data are saved in one transaction: when any of them
					//	fails nothing is registered, instead of leaving a migration with only its first steps
					//	(it would be skipped by the next run because it is already registered)
					Trx.run(transactionName -> {
						MMigration migration = saveMigrationFromXmlNode(ctx, element, finder, transactionName);
						if(migration != null) {
							migrationReferenceId.set(migration.getAD_Migration_ID());
						}
					});
				} catch (Exception e) {
					migrationReferenceId.set(-1);
					log.log(Level.SEVERE, "Migration not imported from " + file + ": " + e.getLocalizedMessage(), e);
				}
			}
		} catch (Exception e) {
			log.log(Level.SEVERE, e.getLocalizedMessage());
		}
		return migrationReferenceId.get();
	}

	private MMigration saveMigrationFromXmlNode(Properties ctx, Element element, MigrationFinder finder, String transactionName) {
		if ( !"Migration".equals(element.getLocalName() ) ) {
			return null;
		}
		String name = element.getAttribute("Name").trim();
		String seqNo = element.getAttribute("SeqNo").trim();
		String entityType = element.getAttribute("EntityType").trim();
		String releaseNo = element.getAttribute("ReleaseNo").trim();
		if(finder.existsMigration(entityType, releaseNo, name, Integer.parseInt(seqNo))) {
			return null;
		}
		MMigration migration = new MMigration(ctx, 0, transactionName);
		migration.setName(name);
		migration.setSeqNo(Integer.parseInt(seqNo));
		migration.setEntityType(entityType);
		migration.setReleaseNo(releaseNo);
		Node comment = element.getElementsByTagName("Comments").item(0);
		if (comment != null) {
			migration.setComments(comment.getTextContent());
		}
		migration.saveEx();
		NodeList children = element.getElementsByTagName("Step");
		Stream<Node> nodeStream = IntStream.range(0, children.getLength())
				.mapToObj(children::item);
		//	Each step is saved inside a savepoint: when it fails only that step is rolled back and it is registered
		//	as Failed with the error, so the migration stays complete and the failure is visible in the dictionary
		//	(StatusCode <> Applied, error on the step) as it always was
		Trx transaction = Trx.get(transactionName, false);
		nodeStream.forEach(elementValue -> {
			Element step = (Element) elementValue;
			if ( "Step".equals(step.getTagName())) {
				Savepoint savepoint = null;
				try {
					savepoint = transaction.setSavepoint(null);
					saveStepFromXmlNode(ctx, migration.getAD_Migration_ID(), step, transactionName);
					transaction.releaseSavepoint(savepoint);
				} catch (Exception e) {
					String error = "Import failed: " + e.getLocalizedMessage();
					log.log(Level.SEVERE, migration + ": Step " + step.getAttribute("SeqNo") + " " + error, e);
					try {
						if (savepoint != null) {
							transaction.rollback(savepoint);
						}
					} catch (SQLException rollbackError) {
						throw new AdempiereException(rollbackError);
					}
					saveFailedStep(ctx, migration.getAD_Migration_ID(), step, error, transactionName);
				}
			}
		});
		return migration;
	}

	/**
	 * Register a step that could not be imported: Failed, without table/data, with the error in ErrorMsg and Comments
	 * (applying it overwrites ErrorMsg, the comment keeps the import error). The migrator repair re-creates it from the XML.
	 */
	private void saveFailedStep(Properties ctx, int migrationId, Element step, String error, String transactionName) {
		MMigrationStep migrationStep = new MMigrationStep(ctx, 0, transactionName);
		migrationStep.setAD_Migration_ID(migrationId);
		migrationStep.setSeqNo(Integer.parseInt(step.getAttribute("SeqNo").trim()));
		migrationStep.setStepType(step.getAttribute("StepType"));
		migrationStep.setStatusCode(MMigrationStep.STATUSCODE_Failed);
		migrationStep.setErrorMsg(error);
		migrationStep.setComments(error);
		migrationStep.setIsDirectLoad(true);
		migrationStep.saveEx();
	}

	private void saveStepFromXmlNode(Properties ctx, int migrationId, Node stepNode, String transactionName) {
		MMigrationStep migrationStep = new MMigrationStep(ctx, 0, transactionName);
		migrationStep.setAD_Migration_ID(migrationId);
		Element step = (Element) stepNode;
		migrationStep.setSeqNo(Integer.parseInt(step.getAttribute("SeqNo")));
		migrationStep.setStepType(step.getAttribute("StepType"));
		migrationStep.setStatusCode(MMigrationStep.STATUSCODE_Unapplied);
		migrationStep.setIsDirectLoad(true);
		migrationStep.saveEx();
		Node comment = (Element) step.getElementsByTagName("Comments").item(0);
		if (comment != null) {
			migrationStep.setComments(comment.getTextContent());
		}
		if(MMigrationStep.STEPTYPE_ApplicationDictionary.equals(migrationStep.getStepType())) {
			NodeList children = step.getElementsByTagName("PO");
			for ( int i = 0; i < children.getLength(); i++ ) {
				Element element = (Element) children.item(i);
				migrationStep.setAction(element.getAttribute("Action"));
				migrationStep.setAD_Table_ID(Integer.parseInt(element.getAttribute("AD_Table_ID")));
				migrationStep.setRecord_ID(Integer.parseInt(element.getAttribute("Record_ID")));
				NodeList data = element.getElementsByTagName("Data");
				for (int j =0 ; j < data.getLength(); j++) {
					saveNodeFromXmlNode(ctx, migrationStep.getAD_MigrationStep_ID(), data.item(j), transactionName);
				}
			}
		} else if (MMigrationStep.STEPTYPE_SQLStatement.equals(migrationStep.getStepType())) {
			migrationStep.setDBType(step.getAttribute("DBType"));

			// If Parse is defined, set it accordingly, else, use the default or ignore
			if (!step.getAttribute("Parse").isEmpty()) {
				migrationStep.setParse("Y".equals(step.getAttribute("Parse")));
			}

			Node sql = step.getElementsByTagName("SQLStatement").item(0);
			if ( sql != null )
				migrationStep.setSQLStatement(sql.getTextContent());
			sql = step.getElementsByTagName("RollbackStatement").item(0);
			if ( sql != null )
				migrationStep.setRollbackStatement(sql.getTextContent());
		}
		migrationStep.setIsDirectLoad(true);
		migrationStep.saveEx();
		log.log(Level.CONFIG, migrationStep.getAD_Migration().toString() + ": Step " + migrationStep.getSeqNo() + " loaded");
	}

	private void saveNodeFromXmlNode(Properties ctx, int stepId, Node item, String transactionName) {
		MMigrationData data = new MMigrationData(ctx, 0, transactionName);
		data.setAD_MigrationStep_ID(stepId);
		Element element = (Element)item;
		data.setIsOldNull("true".equals(element.getAttribute("isOldNull")));
		data.setOldValue(element.getAttribute("oldValue"));
		data.setAD_Column_ID(Integer.parseInt(element.getAttribute("AD_Column_ID")));
		data.setIsNewNull("true".equals(element.getAttribute("isNewNull")));
		data.setNewValue(element.getTextContent());
		data.setIsDirectLoad(true);
		data.saveEx();
	}

	@Override
	public String toString() {
		return "XMLMigration: " + getExtension();
	}
}