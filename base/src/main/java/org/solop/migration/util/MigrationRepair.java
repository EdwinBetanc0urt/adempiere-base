/************************************************************************************
 * Copyright (C) 2012-present E.R.P. Consultores y Asociados, C.A.                  *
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
package org.solop.migration.util;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.adempiere.core.domains.models.I_AD_Migration;
import org.adempiere.core.domains.models.I_AD_MigrationData;
import org.adempiere.core.domains.models.I_AD_MigrationStep;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MColumn;
import org.compiere.model.MMigration;
import org.compiere.model.MMigrationData;
import org.compiere.model.MMigrationStep;
import org.compiere.model.MTable;
import org.compiere.model.Query;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Trx;
import org.compiere.util.Util;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Repair of the migrations registered in AD_Migration against their current XML.
 * <p>
 * The importer skips any migration already registered (Name + SeqNo + EntityType + ReleaseNo), whatever its status,
 * so a failed migration would never take a corrected XML, and an import cut in the middle leaves an Applied migration
 * without some of its steps. This class re-creates from the XML the steps that are not applied (pending, failed or
 * broken by the importer) and applies them in order. Applied steps are kept untouched (rolling them back could drop
 * tables or columns that already hold data), except for the {@link #CHANGED} kind.
 * <p>
 * Kinds (with an optional age, {@code -new} when the migration was registered by this run, {@code -old} otherwise):
 * <ul>
 * <li>{@link #FAILED}: not applied migration with some failed step</li>
 * <li>{@link #PENDING}: not applied migration without failed steps</li>
 * <li>{@link #INCOMPLETE}: Applied migration with steps of its XML that are not registered</li>
 * <li>{@link #EMPTY}: Applied (or partially applied) migration without any step registered</li>
 * <li>{@link #CHANGED}: Applied migration with registered steps that differ from its XML</li>
 * </ul>
 * Used by the process Import migration from XML ({@code MigrationFromXML}) with {@link #DEFAULT_KINDS}, and by the
 * migrator (adempiere-migrate-xml) with the kinds of its REPAIR_MIGRATIONS setting.
 */
public class MigrationRepair {

	/**	Logger	*/
	private static final CLogger log = CLogger.getCLogger(MigrationRepair.class);

	/**	Kind: not applied migration (P/U) with some failed step	*/
	public static final String FAILED = "failed";
	/**	Kind: not applied migration (P/U) without failed steps (never applied, or steps broken by the importer)	*/
	public static final String PENDING = "pending";
	/**	Kind: Applied migration with some steps registered and others of its XML missing (import cut, or steps added to the XML)	*/
	public static final String INCOMPLETE = "incomplete";
	/**	Kind: Applied or partially applied (P) migration without any step registered (steps purged or registered by another tool)	*/
	public static final String EMPTY = "empty";
	/**	Kind: Applied migration with registered steps that differ from its XML (changed XML)	*/
	public static final String CHANGED = "changed";
	/**	Every kind	*/
	public static final List<String> KINDS = List.of(FAILED, PENDING, INCOMPLETE, EMPTY, CHANGED);
	/**	Age suffix: migration registered by this run (imported now)	*/
	public static final String AGE_NEW = "new";
	/**	Age suffix: migration registered before this run	*/
	public static final String AGE_OLD = "old";
	/**	Every kind and age	*/
	public static final String ALL = "all";
	/**	No kind (never repair)	*/
	public static final String NONE = "none";
	/**	Default kinds: everything except re-applying Applied migrations without steps or with a changed XML	*/
	public static final String DEFAULT_KINDS = FAILED + "," + PENDING + "," + INCOMPLETE;
	/**	Empty mode: register the steps of the XML and execute only what is missing in the database	*/
	public static final String EMPTY_FILL = "fill";
	/**	Empty mode: re-create and execute every step of the XML	*/
	public static final String EMPTY_REAPPLY = "reapply";

	/**
	 * Receives what the repair does, to count or report it (e.g. the status file of the migrator)
	 */
	public interface Listener {
		/**	A noteworthy message, already logged	*/
		default void warning(String message) {}
		/**	A migration of the kind-age pair was repaired	*/
		default void repaired(String kind) {}
		/**	Migrations of the kind-age pair that were found but not repaired (kind not selected)	*/
		default void skipped(String kind, int count) {}
		/**	A step registered by the fill mode of the empty kind, by case	*/
		default void filled(String fillCase) {}
	}

	/**	Kind-age pairs to repair (e.g. failed-old, empty-new)	*/
	private final Set<String> kinds;
	/**	How the empty kind is repaired	*/
	private final String emptyMode;
	/**	Start of the run: migrations created from here on are new	*/
	private final Timestamp runStart;
	/**	Receives what is done	*/
	private final Listener listener;

	/**
	 * @param kinds kind-age pairs to repair, see {@link #parseKinds(String)}
	 * @param emptyMode {@link #EMPTY_FILL} or {@link #EMPTY_REAPPLY}
	 * @param runStart start of the run: migrations created from here on are new (null: every migration is old)
	 * @param listener receives what is done (null for none)
	 */
	public MigrationRepair(Set<String> kinds, String emptyMode, Timestamp runStart, Listener listener) {
		this.kinds = kinds == null ? Set.of() : new TreeSet<>(kinds);
		this.emptyMode = parseEmptyMode(emptyMode);
		this.runStart = runStart;
		this.listener = listener == null ? new Listener() {} : listener;
	}

	/**
	 * Repair with {@link #DEFAULT_KINDS} (failed, pending and incomplete of any age)
	 * @param runStart start of the run
	 * @param listener receives what is done (null for none)
	 */
	public static MigrationRepair newDefault(Timestamp runStart, Listener listener) {
		return new MigrationRepair(parseKinds(DEFAULT_KINDS), EMPTY_FILL, runStart, listener);
	}

	/**
	 * Kind-age pairs of a list separated by commas: a kind of {@link #KINDS} with an optional {@code -new} / {@code -old},
	 * or {@link #ALL}, {@link #AGE_NEW}, {@link #AGE_OLD}, {@link #NONE}. Empty is {@link #DEFAULT_KINDS}.
	 * @throws AdempiereException when a value is not valid
	 */
	public static Set<String> parseKinds(String configured) {
		String value = Util.isEmpty(configured, true) ? DEFAULT_KINDS : configured;
		Set<String> kinds = new TreeSet<>();
		boolean none = false;
		for (String rawToken : value.split(",")) {
			String token = rawToken.trim().toLowerCase(Locale.ROOT);
			if (token.isEmpty()) {
				continue;
			}
			if (token.equals(NONE)) {
				none = true;
				continue;
			}
			if (token.equals(ALL) || token.equals(AGE_NEW) || token.equals(AGE_OLD)) {
				for (String kind : KINDS) {
					if (!token.equals(AGE_OLD)) {
						kinds.add(kind + "-" + AGE_NEW);
					}
					if (!token.equals(AGE_NEW)) {
						kinds.add(kind + "-" + AGE_OLD);
					}
				}
				continue;
			}
			String kind = token;
			String age = null;
			int dash = token.lastIndexOf('-');
			if (dash > 0) {
				kind = token.substring(0, dash);
				age = token.substring(dash + 1);
			}
			if (!KINDS.contains(kind) || (age != null && !age.equals(AGE_NEW) && !age.equals(AGE_OLD))) {
				throw new AdempiereException("Invalid repair kind => " + rawToken.trim()
					+ " (use " + String.join(", ", KINDS) + " with optional -old / -new, separated by commas; all, none, new or old)");
			}
			if (age == null || age.equals(AGE_NEW)) {
				kinds.add(kind + "-" + AGE_NEW);
			}
			if (age == null || age.equals(AGE_OLD)) {
				kinds.add(kind + "-" + AGE_OLD);
			}
		}
		if (none && !kinds.isEmpty()) {
			throw new AdempiereException("Invalid repair kinds => " + configured + " (none can not be combined)");
		}
		return kinds;
	}

	/**
	 * Empty mode: {@link #EMPTY_FILL} (default, also when empty) or {@link #EMPTY_REAPPLY}
	 * @throws AdempiereException when the value is not valid
	 */
	public static String parseEmptyMode(String configured) {
		String mode = Util.isEmpty(configured, true) ? EMPTY_FILL : configured.trim().toLowerCase(Locale.ROOT);
		if (!mode.equals(EMPTY_FILL) && !mode.equals(EMPTY_REAPPLY)) {
			throw new AdempiereException("Invalid repair empty mode => " + configured + " (use fill or reapply)");
		}
		return mode;
	}

	/**
	 * Kind-age pairs repaired
	 */
	public Set<String> getKinds() {
		return kinds;
	}

	/**
	 * How the empty kind is repaired
	 */
	public String getEmptyMode() {
		return emptyMode;
	}

	/**
	 * Key used by the importer to detect an already registered migration. The release is normalized (see
	 * {@link #normalizeRelease(String)}): a migration registered without ReleaseNo (NULL) matches its XML without it.
	 * The SeqNo too (see {@link #normalizeSeqNo(String)}): AD_Migration.SeqNo is numeric, so an XML with SeqNo="00040"
	 * is registered as 40.
	 */
	public static String getMigrationKey(String name, String seqNo, String entityType, String releaseNo) {
		return trim(name) + "|" + normalizeSeqNo(seqNo) + "|" + trim(entityType) + "|" + normalizeRelease(releaseNo);
	}

	/**
	 * Key of a migration XML element
	 */
	public static String getMigrationKey(Element migration) {
		return getMigrationKey(migration.getAttribute("Name"), migration.getAttribute("SeqNo"),
			migration.getAttribute("EntityType"), migration.getAttribute("ReleaseNo"));
	}

	/**
	 * Key of a registered migration
	 */
	public static String getMigrationKey(MMigration migration) {
		return getMigrationKey(migration.getName(), String.valueOf(migration.getSeqNo()), migration.getEntityType(), migration.getReleaseNo());
	}

	/**
	 * SeqNo as it is compared: a numeric value without leading zeros (as the database stores it), else trimmed
	 */
	public static String normalizeSeqNo(String seqNo) {
		String value = trim(seqNo);
		return value.matches("\\d+") ? value.replaceFirst("^0+(?=\\d)", "") : value;
	}

	/**
	 * ReleaseNo as it is compared: without surrounding spaces and in lower case (it admits letters, e.g. 3.9.0.a or
	 * EE11-1.0.0), and empty when it is not declared (NULL in AD_Migration, or an empty attribute in the XML)
	 */
	public static String normalizeRelease(String releaseNo) {
		return releaseNo == null ? "" : releaseNo.trim().toLowerCase(Locale.ROOT);
	}

	/**
	 * Trimmed value, empty when null
	 */
	private static String trim(String value) {
		return value == null ? "" : value.trim();
	}

	/**
	 * Read every &lt;Migration&gt; of the XML files (build.xml and files that are not XML are skipped). A migration repeated
	 * with the same content (ignoring the whitespace between elements) is kept once.
	 * @param files XML files, in import order
	 * @return migration element by key (Name|SeqNo|EntityType|ReleaseNo)
	 * @throws AdempiereException when a file can not be parsed, or a migration is repeated with a different content:
	 * the importer would register both, and only one can be repaired
	 */
	public static Map<String, Element> loadXmlMigrations(List<File> files) {
		Map<String, Element> migrations = new HashMap<>();
		Map<String, File> fileByKey = new HashMap<>();
		List<String> duplicates = new ArrayList<>();
		try {
			DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
			for (File file : files) {
				if (!file.getName().endsWith(".xml") || file.getName().equals("build.xml")) {
					continue;
				}
				NodeList nodes = builder.parse(file).getDocumentElement().getElementsByTagName("Migration");
				for (int i = 0; i < nodes.getLength(); i++) {
					Element migration = (Element) nodes.item(i);
					String key = getMigrationKey(migration);
					File previousFile = fileByKey.putIfAbsent(key, file);
					if (previousFile != null) {
						if (isSameMigration(migrations.get(key), migration)) {
							log.log(Level.WARNING, "Migration " + key + " is repeated with the same content: kept " + previousFile + ", skipped " + file);
						} else {
							duplicates.add(key + " => " + previousFile + " , " + file);
						}
						continue;
					}
					migrations.put(key, migration);
				}
			}
		} catch (Exception e) {
			throw new AdempiereException("Error parsing migration XML files: " + e.getLocalizedMessage(), e);
		}
		if (!duplicates.isEmpty()) {
			duplicates.forEach(duplicate -> log.log(Level.SEVERE, "Duplicate migration (Name|SeqNo|EntityType|ReleaseNo) in " + duplicate));
			throw new AdempiereException("Duplicate migrations with different content: " + String.join("; ", duplicates));
		}
		return migrations;
	}

	/**
	 * Same migration: equal XML ignoring the whitespace between elements
	 */
	public static boolean isSameMigration(Element first, Element second) {
		if (first == null || second == null) {
			return false;
		}
		Node firstCopy = first.cloneNode(true);
		Node secondCopy = second.cloneNode(true);
		removeWhitespaceNodes(firstCopy);
		removeWhitespaceNodes(secondCopy);
		return firstCopy.isEqualNode(secondCopy);
	}

	/**
	 * Remove the text nodes with only whitespace (indentation) under the node
	 */
	private static void removeWhitespaceNodes(Node node) {
		NodeList children = node.getChildNodes();
		for (int i = children.getLength() - 1; i >= 0; i--) {
			Node child = children.item(i);
			if (child.getNodeType() == Node.TEXT_NODE && child.getTextContent().trim().isEmpty()) {
				node.removeChild(child);
			} else if (child.getNodeType() == Node.ELEMENT_NODE) {
				removeWhitespaceNodes(child);
			}
		}
	}

	/**
	 * Releases declared by the XML migrations (normalized), plus the release of their folder when it is known
	 * @param xmlMigrations migrations by key
	 * @param folderRelease release of the folder of the files, null when they are not in a release folder
	 */
	public static Set<String> getReleases(Map<String, Element> xmlMigrations, String folderRelease) {
		Set<String> releases = new TreeSet<>();
		if (!Util.isEmpty(folderRelease, true)) {
			releases.add(normalizeRelease(folderRelease));
		}
		//	An empty ReleaseNo is not a release: those migrations are matched by Name (getNamesWithoutRelease)
		xmlMigrations.values().stream()
			.map(migration -> normalizeRelease(migration.getAttribute("ReleaseNo")))
			.filter(release -> !release.isEmpty())
			.forEach(releases::add);
		return releases;
	}

	/**
	 * Name of the XML migrations declared without ReleaseNo
	 */
	public static Set<String> getNamesWithoutRelease(Map<String, Element> xmlMigrations) {
		Set<String> names = new TreeSet<>();
		xmlMigrations.values().stream()
			.filter(migration -> normalizeRelease(migration.getAttribute("ReleaseNo")).isEmpty())
			.forEach(migration -> names.add(migration.getAttribute("Name").trim()));
		return names;
	}

	/**
	 * SQL condition (with its parameters) for the AD_Migration records of the releases. ReleaseNo is compared trimmed
	 * and in lower case, like {@link #normalizeRelease(String)}. A migration registered without ReleaseNo is included
	 * only when its Name is one of the XML migrations declared without ReleaseNo, so other migrations without release
	 * (old manual ones) are not repaired. The empty test is NULLIF(TRIM(...), '') IS NULL, which works in PostgreSQL and
	 * in Oracle (where '' is NULL). The functions on the column skip its index, accepted: AD_Migration is small.
	 * @param alias table alias with its dot (e.g. "m.") or empty
	 * @param releases normalized releases (never empty strings)
	 * @param namesWithoutRelease Name of the XML migrations declared without ReleaseNo
	 * @param parameters receives the parameters of the condition, in order
	 */
	public static String getReleaseCondition(String alias, Set<String> releases, Set<String> namesWithoutRelease, List<Object> parameters) {
		String releaseColumn = alias + I_AD_Migration.COLUMNNAME_ReleaseNo;
		List<String> conditions = new ArrayList<>();
		if (!releases.isEmpty()) {
			conditions.add("LOWER(TRIM(" + releaseColumn + ")) IN (" + getPlaceholders(releases) + ")");
			parameters.addAll(releases);
		}
		if (!namesWithoutRelease.isEmpty()) {
			conditions.add("(NULLIF(TRIM(" + releaseColumn + "), '') IS NULL AND TRIM(" + alias + I_AD_Migration.COLUMNNAME_Name
				+ ") IN (" + getPlaceholders(namesWithoutRelease) + "))");
			parameters.addAll(namesWithoutRelease);
		}
		if (conditions.isEmpty()) {
			return "1=2";
		}
		return "(" + String.join(" OR ", conditions) + ")";
	}

	/**
	 * SQL placeholders for an IN list: ?, ?, ...
	 */
	private static String getPlaceholders(Collection<?> values) {
		return values.stream().map(value -> "?").collect(Collectors.joining(", "));
	}

	/**
	 * Kind-age pair of a migration: new when this run registered it
	 */
	private String getKind(MMigration migration, String kind) {
		boolean isNew = runStart != null && migration.getCreated() != null && !migration.getCreated().before(runStart);
		return kind + "-" + (isNew ? AGE_NEW : AGE_OLD);
	}

	/**
	 * True when the kind is repaired with any age
	 */
	private boolean isKindListed(String kind) {
		return kinds.contains(kind + "-" + AGE_NEW) || kinds.contains(kind + "-" + AGE_OLD);
	}

	/**
	 * Log a noteworthy message and pass it to the listener
	 */
	private void warn(String message) {
		log.log(Level.WARNING, message);
		listener.warning(message);
	}

	/**
	 * Re-create from the current XML the steps that are not applied (pending, failed or broken) of the registered
	 * migrations of the releases, and apply them in order. The kinds (failed, pending, incomplete, empty, changed) and
	 * ages (old / new) of this repair choose what is done.
	 * @param releases normalized releases of the XML migrations (see {@link #getReleases(Map, String)})
	 * @param xmlMigrations migrations of the XML files by key
	 * @param afterImport true when called after the importer: also report XML migrations that were not registered
	 * @param isRepairApplied true to also repair Applied migrations (incomplete, empty, changed); false to repair only
	 * what is not applied (e.g. older releases)
	 * @param attempted keys of the migrations already repaired in this run; they are not retried (one attempt
	 * per migration and run), only reported as pending while they stay not applied
	 * @return migrations still not applied (empty when everything is applied)
	 */
	public List<String> repair(Set<String> releases, Map<String, Element> xmlMigrations, boolean afterImport, boolean isRepairApplied, Set<String> attempted) {
		List<String> pending = new ArrayList<>();
		Set<String> registered = new HashSet<>();
		//	Oldest migration registered for each key: the original, the newer ones are importer duplicates
		Map<String, MMigration> originals = new HashMap<>();
		//	Migrations registered without ReleaseNo are included only when the XML declare them without it
		Set<String> namesWithoutRelease = getNamesWithoutRelease(xmlMigrations);
		List<Object> parameters = new ArrayList<>();
		List<MMigration> migrations = new Query(Env.getCtx(), I_AD_Migration.Table_Name,
				getReleaseCondition("", releases, namesWithoutRelease, parameters), null)
			.setParameters(parameters)
			.setOnlyActiveRecords(true)
			.setOrderBy(I_AD_Migration.COLUMNNAME_SeqNo + ", " + I_AD_Migration.COLUMNNAME_AD_Migration_ID)
			.list();
		//	Detected even when not repaired, to count them in the log
		Map<Integer, Set<Integer>> registeredSeqNos = getRegisteredSeqNos(releases, namesWithoutRelease);
		Set<Integer> withFailedSteps = getMigrationsWithFailedSteps(releases, namesWithoutRelease);
		//	Records deleted by the XML (to not re-create in fill mode what a later migration removes)
		Map<String, Set<String>> xmlDeletes = getXmlDeletes(xmlMigrations);
		int repaired = 0;
		Map<String, Integer> skipped = new TreeMap<>();
		for (MMigration migration : migrations) {
			String key = getMigrationKey(migration);
			//	Applied steps to re-create because their XML changed (kind changed)
			Set<Integer> changedSeqNos = Set.of();
			//	Steps of the XML not registered are left out (Applied migration whose incomplete kind is not repaired)
			boolean skipMissingSteps = false;
			//	Kind-age pairs of the migration (one, or incomplete and changed together)
			List<String> migrationKinds = new ArrayList<>();
			//	Empty kind repaired by fill mode (register the steps, execute only what is missing)
			boolean fill = false;
			if (!registered.add(key)) {
				//	Same key already seen with a lower AD_Migration_ID: the importer registered it again (its finder
				//	can lose keys when it loads them in parallel). Never apply nor roll back a duplicate. When the
				//	original is applied, whatever the duplicate applied is the same XML, so only its record is dropped;
				//	otherwise it is dropped only if nothing of it was applied, else left for a manual review
				boolean originalApplied = MMigration.STATUSCODE_Applied.equals(originals.get(key).getStatusCode());
				if (removeDuplicateMigration(migration, originalApplied)) {
					log.log(Level.WARNING, "Removed duplicate " + migration + " (AD_Migration_ID=" + migration.getAD_Migration_ID() + ")");
				} else {
					log.log(Level.SEVERE, "Duplicate " + migration + " (AD_Migration_ID=" + migration.getAD_Migration_ID() + ") has applied steps: review it manually");
					pending.add("Duplicate with applied steps: " + migration + " (AD_Migration_ID=" + migration.getAD_Migration_ID() + ")");
				}
				continue;
			}
			originals.put(key, migration);
			Element xmlMigration = xmlMigrations.get(key);
			if (xmlMigration == null) {
				//	Not part of the XML files (manual or removed): nothing to re-create
				continue;
			}
			//	Whatever is re-applied here runs after every newer migration already in the database and can
			//	overwrite what they changed in the same records: the kinds and ages choose what is repaired
			if (MMigration.STATUSCODE_Applied.equals(migration.getStatusCode())) {
				if (!isRepairApplied) {
					continue;
				}
				Set<Integer> registeredOfMigration = registeredSeqNos.getOrDefault(migration.getAD_Migration_ID(), Set.of());
				if (registeredOfMigration.isEmpty()) {
					//	Applied without any step: its steps were purged (or it was registered by another tool)
					String kind = getKind(migration, EMPTY);
					if (!kinds.contains(kind)) {
						skipped.merge(kind, 1, Integer::sum);
						continue;
					}
					migrationKinds.add(kind);
					fill = EMPTY_FILL.equals(emptyMode);
					log.log(Level.WARNING, "Applied " + migration + " has no step registered (" + kind + "): "
						+ (fill ? "filling its steps from the XML" : "re-applying its XML"));
				} else {
					//	An import cut in the middle registers only the first steps, and the migration becomes Applied
					//	once those are applied (or the XML got new steps): re-create the steps that are not registered
					Set<Integer> missingSeqNos = getXmlSeqNos(xmlMigration);
					missingSeqNos.removeAll(registeredOfMigration);
					boolean incomplete = !missingSeqNos.isEmpty();
					if (incomplete) {
						String kind = getKind(migration, INCOMPLETE);
						if (kinds.contains(kind)) {
							migrationKinds.add(kind);
						} else {
							skipped.merge(kind, 1, Integer::sum);
							incomplete = false;
							skipMissingSteps = true;
						}
					}
					//	Registered steps that differ from the current XML (changed after it was imported): compared only
					//	when the kind is listed (it reads every step)
					String changedKind = getKind(migration, CHANGED);
					if (isKindListed(CHANGED)) {
						Set<Integer> changed = getChangedSeqNos(migration, xmlMigration);
						if (!changed.isEmpty()) {
							if (kinds.contains(changedKind)) {
								changedSeqNos = changed;
								migrationKinds.add(changedKind);
							} else {
								skipped.merge(changedKind, 1, Integer::sum);
							}
						}
					}
					if (!incomplete && changedSeqNos.isEmpty()) {
						continue;
					}
					log.log(Level.WARNING, "Applied " + migration + " " + migrationKinds + ": steps of its XML not registered="
						+ (incomplete ? missingSeqNos : "[]") + ", changed=" + changedSeqNos);
				}
			} else {
				//	Not applied: partially applied (P) without any step registered is empty (its steps were purged after
				//	applying part of them); otherwise failed when some step failed, pending when not (U without steps
				//	was never applied: a normal first application)
				boolean partialWithoutSteps = MMigration.STATUSCODE_PartiallyApplied.equals(migration.getStatusCode())
					&& registeredSeqNos.getOrDefault(migration.getAD_Migration_ID(), Set.of()).isEmpty();
				String kind = getKind(migration, partialWithoutSteps ? EMPTY
					: withFailedSteps.contains(migration.getAD_Migration_ID()) ? FAILED : PENDING);
				if (!kinds.contains(kind)) {
					skipped.merge(kind, 1, Integer::sum);
					pending.add(migration.toString());
					continue;
				}
				migrationKinds.add(kind);
				if (partialWithoutSteps) {
					fill = EMPTY_FILL.equals(emptyMode);
					log.log(Level.WARNING, "Partially applied " + migration + " has no step registered (" + kind + "): "
						+ (fill ? "filling its steps from the XML" : "re-applying its XML"));
				}
			}
			if (!attempted.add(key)) {
				//	Already tried in this run and still not applied: report it, do not retry
				pending.add(migration.toString());
				continue;
			}
			try {
				boolean done = fill ? fillMigration(migration, xmlMigration, key, xmlDeletes)
					: repairMigration(migration, xmlMigration, changedSeqNos, skipMissingSteps);
				if (done) {
					repaired++;
					migrationKinds.forEach(listener::repaired);
				} else {
					pending.add(migration.toString());
				}
			} catch (Exception e) {
				log.log(Level.SEVERE, "Repair failed for " + migration + ": " + e.getLocalizedMessage(), e);
				pending.add(migration.toString());
			}
		}
		if (afterImport) {
			xmlMigrations.keySet().stream()
				.filter(key -> !registered.contains(key))
				.sorted()
				.forEach(key -> pending.add("Not imported: " + key));
		}
		if (!skipped.isEmpty()) {
			log.log(Level.INFO, "Migrations not repaired by kind (repaired kinds="
				+ (kinds.isEmpty() ? NONE : kinds) + "): " + skipped);
			skipped.forEach(listener::skipped);
		}
		log.log(Level.INFO, "Repair of not applied migrations (" + (afterImport ? "after" : "before") + " import): Repaired=" + repaired + " Pending=" + pending.size());
		return pending;
	}

	/**
	 * SeqNo of the steps of a migration XML
	 */
	private static Set<Integer> getXmlSeqNos(Element xmlMigration) {
		Set<Integer> seqNos = new HashSet<>();
		NodeList xmlSteps = xmlMigration.getElementsByTagName("Step");
		for (int i = 0; i < xmlSteps.getLength(); i++) {
			seqNos.add(Integer.parseInt(((Element) xmlSteps.item(i)).getAttribute("SeqNo").trim()));
		}
		return seqNos;
	}

	/**
	 * SeqNo of the registered steps of each migration of the releases (one query)
	 * @return step SeqNo by AD_Migration_ID
	 */
	private static Map<Integer, Set<Integer>> getRegisteredSeqNos(Set<String> releases, Set<String> namesWithoutRelease) {
		Map<Integer, Set<Integer>> seqNos = new HashMap<>();
		List<Object> parameters = new ArrayList<>();
		String sql = "SELECT s.AD_Migration_ID, s.SeqNo FROM AD_MigrationStep s"
			+ " JOIN AD_Migration m ON (m.AD_Migration_ID = s.AD_Migration_ID)"
			+ " WHERE " + getReleaseCondition("m.", releases, namesWithoutRelease, parameters);
		PreparedStatement statement = null;
		ResultSet resultSet = null;
		try {
			statement = DB.prepareStatement(sql, null);
			int index = 1;
			for (Object parameter : parameters) {
				statement.setString(index++, (String) parameter);
			}
			resultSet = statement.executeQuery();
			while (resultSet.next()) {
				seqNos.computeIfAbsent(resultSet.getInt(1), id -> new HashSet<>()).add(resultSet.getInt(2));
			}
		} catch (SQLException e) {
			throw new AdempiereException("Error reading the registered migration steps", e);
		} finally {
			DB.close(resultSet, statement);
		}
		return seqNos;
	}

	/**
	 * Migrations of the releases with some failed step (StatusCode F)
	 */
	private static Set<Integer> getMigrationsWithFailedSteps(Set<String> releases, Set<String> namesWithoutRelease) {
		Set<Integer> migrationIds = new HashSet<>();
		List<Object> parameters = new ArrayList<>();
		String sql = "SELECT DISTINCT s.AD_Migration_ID FROM AD_MigrationStep s"
			+ " JOIN AD_Migration m ON (m.AD_Migration_ID = s.AD_Migration_ID)"
			+ " WHERE s.StatusCode = '" + MMigrationStep.STATUSCODE_Failed + "' AND " + getReleaseCondition("m.", releases, namesWithoutRelease, parameters);
		PreparedStatement statement = null;
		ResultSet resultSet = null;
		try {
			statement = DB.prepareStatement(sql, null);
			int index = 1;
			for (Object parameter : parameters) {
				statement.setString(index++, (String) parameter);
			}
			resultSet = statement.executeQuery();
			while (resultSet.next()) {
				migrationIds.add(resultSet.getInt(1));
			}
		} catch (SQLException e) {
			throw new AdempiereException("Error reading the failed migration steps", e);
		} finally {
			DB.close(resultSet, statement);
		}
		return migrationIds;
	}

	/**
	 * A step is broken when the importer saved it but failed before loading its PO (no table)
	 */
	private static boolean isBrokenStep(MMigrationStep step) {
		if (!MMigrationStep.STEPTYPE_ApplicationDictionary.equals(step.getStepType())) {
			return false;
		}
		//	The importer sets Action/AD_Table_ID/Record_ID in the last save, after the data: a step without
		//	table is the signature of a failed import. A step with table but without data can be legitimate
		//	(e.g. an update without changed columns), so it is not treated as broken.
		return step.getAD_Table_ID() <= 0;
	}

	/**
	 * Delete the record of a duplicate migration (with its steps and data), never rolling it back: when the original
	 * is applied, or when none of the duplicate steps was applied
	 * @param originalApplied the original migration (oldest with the same key) is applied
	 * @return true when it was deleted, false when it has applied steps, the original is not applied, and it was kept
	 */
	private static boolean removeDuplicateMigration(MMigration migration, boolean originalApplied) {
		if (!originalApplied) {
			int appliedSteps = DB.getSQLValueEx(null, "SELECT COUNT(*) FROM AD_MigrationStep WHERE AD_Migration_ID = ? AND StatusCode = ?",
				migration.getAD_Migration_ID(), MMigrationStep.STATUSCODE_Applied);
			if (appliedSteps > 0) {
				return false;
			}
		}
		//	The data, steps and migration are deleted in one transaction: with autocommit an error in the middle left
		//	the migration without steps or the steps without data
		// DB.executeUpdateEx("DELETE FROM AD_MigrationData WHERE AD_MigrationStep_ID IN (SELECT AD_MigrationStep_ID FROM AD_MigrationStep WHERE AD_Migration_ID = ?)",
		// 	new Object[]{migration.getAD_Migration_ID()}, null);
		// DB.executeUpdateEx("DELETE FROM AD_MigrationStep WHERE AD_Migration_ID = ?", new Object[]{migration.getAD_Migration_ID()}, null);
		// DB.executeUpdateEx("DELETE FROM AD_Migration WHERE AD_Migration_ID = ?", new Object[]{migration.getAD_Migration_ID()}, null);
		Trx.run(trxName -> {
			DB.executeUpdateEx("DELETE FROM AD_MigrationData WHERE AD_MigrationStep_ID IN (SELECT AD_MigrationStep_ID FROM AD_MigrationStep WHERE AD_Migration_ID = ?)",
				new Object[]{migration.getAD_Migration_ID()}, trxName);
			DB.executeUpdateEx("DELETE FROM AD_MigrationStep WHERE AD_Migration_ID = ?", new Object[]{migration.getAD_Migration_ID()}, trxName);
			DB.executeUpdateEx("DELETE FROM AD_Migration WHERE AD_Migration_ID = ?", new Object[]{migration.getAD_Migration_ID()}, trxName);
		});
		return true;
	}

	/**
	 * GenerateSurrogateKeys creates a UUID column (with a local AD_Column_ID) for every table without one. When it runs
	 * while the XML insert of the UUID column of a new table is still not applied, that insert fails on the unique
	 * (AD_Table_ID, ColumnName) and every step that references its AD_Column_ID fails after it. For each XML insert
	 * of a UUID column that is not applied, delete the other UUID column of its table, so that the XML one is
	 * inserted with its own AD_Column_ID. The physical column is kept (the XML column syncs it); the XML and the
	 * migration records are not changed. A UUID column inserted by a migration or used by an AD_Field is kept, for a
	 * manual review. Call it before repairing and importing.
	 * @param xmlMigrations migrations of the XML files
	 * @return UUID columns removed
	 */
	public static int removeGeneratedUuidColumns(Map<String, Element> xmlMigrations) {
		int removed = 0;
		for (Element migration : xmlMigrations.values()) {
			NodeList pos = migration.getElementsByTagName("PO");
			for (int i = 0; i < pos.getLength(); i++) {
				Element po = (Element) pos.item(i);
				if (!"AD_Column".equals(po.getAttribute("Table")) || !"I".equals(po.getAttribute("Action"))) {
					continue;
				}
				String columnName = null;
				String tableId = null;
				NodeList data = po.getElementsByTagName("Data");
				for (int j = 0; j < data.getLength(); j++) {
					Element value = (Element) data.item(j);
					if ("ColumnName".equals(value.getAttribute("Column"))) {
						columnName = value.getTextContent().trim();
					} else if ("AD_Table_ID".equals(value.getAttribute("Column"))) {
						tableId = value.getTextContent().trim();
					}
				}
				if (!"UUID".equalsIgnoreCase(columnName) || Util.isEmpty(tableId, true) || Util.isEmpty(po.getAttribute("Record_ID"), true)) {
					continue;
				}
				int xmlColumnId = Integer.parseInt(po.getAttribute("Record_ID").trim());
				int tableIdValue = Integer.parseInt(tableId);
				//	Already applied: the XML column is (or was) in place, nothing to free
				int applied = DB.getSQLValueEx(
					null,
					"SELECT COUNT(*) FROM AD_MigrationStep WHERE AD_Table_ID = 101 AND Action = 'I' AND Record_ID = ? AND StatusCode = 'A'",
					xmlColumnId
				);
				if (applied > 0) {
					continue;
				}
				int otherColumnId = DB.getSQLValueEx(
					null,
					"SELECT MAX(AD_Column_ID) FROM AD_Column WHERE AD_Table_ID = ? AND UPPER(ColumnName) = 'UUID' AND AD_Column_ID <> ?",
					tableIdValue, xmlColumnId
				);
				if (otherColumnId <= 0) {
					continue;
				}
				//	Inserted by a migration: it comes from an XML, it is not a generated one
				int fromMigration = DB.getSQLValueEx(
					null,
					"SELECT COUNT(*) FROM AD_MigrationStep WHERE AD_Table_ID = 101 AND Action = 'I' AND Record_ID = ?",
					otherColumnId
				);
				if (fromMigration > 0) {
					log.log(Level.WARNING, "UUID column AD_Column_ID=" + otherColumnId + " of AD_Table_ID=" + tableIdValue
						+ " was inserted by a migration: not removed, the XML insert of AD_Column_ID=" + xmlColumnId + " will fail; review it manually");
					continue;
				}
				int fields = DB.getSQLValueEx(
					null,
					"SELECT COUNT(*) FROM AD_Field WHERE AD_Column_ID = ?",
					otherColumnId
				);
				if (fields > 0) {
					log.log(Level.WARNING, "UUID column AD_Column_ID=" + otherColumnId + " of AD_Table_ID=" + tableIdValue
						+ " is used by " + fields + " field(s): not removed, the XML insert of AD_Column_ID=" + xmlColumnId + " will fail; review it manually");
					continue;
				}
				String trxName = Trx.createTrxName("UUIDColumn");
				Trx trx = Trx.get(trxName, true);
				try {
					DB.executeUpdateEx("DELETE FROM AD_Column_Trl WHERE AD_Column_ID = ?", new Object[]{otherColumnId}, trxName);
					DB.executeUpdateEx("DELETE FROM AD_Column WHERE AD_Column_ID = ?", new Object[]{otherColumnId}, trxName);
					trx.commit(true);
					removed++;
					log.log(Level.WARNING, "Removed UUID column AD_Column_ID=" + otherColumnId + " of AD_Table_ID=" + tableIdValue
						+ " (not from the XML): the XML inserts AD_Column_ID=" + xmlColumnId);
				} catch (Exception e) {
					trx.rollback();
					log.log(Level.WARNING, "UUID column AD_Column_ID=" + otherColumnId + " of AD_Table_ID=" + tableIdValue
						+ " could not be removed (still referenced): " + e.getLocalizedMessage());
				} finally {
					trx.close();
				}
			}
		}
		log.log(Level.INFO, "UUID columns not from the XML removed=" + removed);
		return removed;
	}

	/**
	 * Delete a not applied migration step and its data with plain SQL: PO.delete fires model validators and
	 * record checks that fail without role/session and hide the database error
	 */
	private static void deleteStep(MMigrationStep step) {
		DB.executeUpdateEx("DELETE FROM AD_MigrationData WHERE AD_MigrationStep_ID = ?", new Object[]{step.getAD_MigrationStep_ID()}, null);
		DB.executeUpdateEx("DELETE FROM AD_MigrationStep WHERE AD_MigrationStep_ID = ?", new Object[]{step.getAD_MigrationStep_ID()}, null);
	}

	/**
	 * Records deleted by the XML migrations: {@code table|Record_ID} (lower case table) and the keys of the
	 * migrations that delete them
	 */
	private static Map<String, Set<String>> getXmlDeletes(Map<String, Element> xmlMigrations) {
		Map<String, Set<String>> deletes = new HashMap<>();
		xmlMigrations.forEach((key, xmlMigration) -> {
			NodeList pos = xmlMigration.getElementsByTagName("PO");
			for (int i = 0; i < pos.getLength(); i++) {
				Element po = (Element) pos.item(i);
				if ("D".equals(po.getAttribute("Action"))) {
					deletes.computeIfAbsent(po.getAttribute("Table").toLowerCase(Locale.ROOT) + "|" + toInt(po.getAttribute("Record_ID")),
						record -> new HashSet<>()).add(key);
				}
			}
		});
		return deletes;
	}

	/**
	 * Fill mode of the empty kind (migration Applied or partially applied without any step registered, e.g. purged steps):
	 * register every step of its XML and execute only what is missing in the database, so nothing newer is overwritten.
	 * <ul>
	 * <li>Insert of a record that exists: registered as applied, not executed</li>
	 * <li>Insert of a missing record: executed, unless another migration deletes it (XML or registered
	 * step) or it is a translation whose parent does not exist</li>
	 * <li>Update: executed only over a record inserted by this fill; otherwise registered</li>
	 * <li>Delete and SQL: registered, never executed (a delete of a record that still exists is reported)</li>
	 * <li>Record that can not be checked (multi key without its parent values): registered and reported</li>
	 * </ul>
	 * A step that fails when executed stays failed (e.g. the same record exists with another ID): the migration ends
	 * partially applied and is reported.
	 * @return true when the migration ends Applied
	 */
	private boolean fillMigration(MMigration migration, Element xmlMigration, String key, Map<String, Set<String>> xmlDeletes) {
		List<Element> xmlSteps = new ArrayList<>();
		NodeList nodes = xmlMigration.getElementsByTagName("Step");
		for (int i = 0; i < nodes.getLength(); i++) {
			xmlSteps.add((Element) nodes.item(i));
		}
		xmlSteps.sort(Comparator.comparingInt(step -> toInt(step.getAttribute("SeqNo"))));
		//	Last step of this same XML that deletes each record (table|Record_ID): an insert followed by its delete in the
		//	same migration is a record the migration removes, never re-created
		Map<String, Integer> ownDeletes = new HashMap<>();
		for (Element xmlStep : xmlSteps) {
			NodeList pos = xmlStep.getElementsByTagName("PO");
			for (int i = 0; i < pos.getLength(); i++) {
				Element po = (Element) pos.item(i);
				if ("D".equals(po.getAttribute("Action"))) {
					ownDeletes.merge(po.getAttribute("Table").toLowerCase(Locale.ROOT) + "|" + toInt(po.getAttribute("Record_ID")),
						toInt(xmlStep.getAttribute("SeqNo")), Math::max);
				}
			}
		}
		Set<String> created = new HashSet<>();
		Map<String, Integer> cases = new TreeMap<>();
		List<String> notes = new ArrayList<>();
		for (Element xmlStep : xmlSteps) {
			int seqNo = toInt(xmlStep.getAttribute("SeqNo"));
			MMigrationStep.fromXmlNode(migration, xmlStep);
			MMigrationStep step = new Query(Env.getCtx(), I_AD_MigrationStep.Table_Name,
					I_AD_MigrationStep.COLUMNNAME_AD_Migration_ID + " = ? AND " + I_AD_MigrationStep.COLUMNNAME_SeqNo + " = ?", null)
				.setParameters(migration.getAD_Migration_ID(), seqNo)
				.setOrderBy(I_AD_MigrationStep.COLUMNNAME_AD_MigrationStep_ID + " DESC")
				.first();
			if (step == null) {
				notes.add("step " + seqNo + " not registered");
				continue;
			}
			String fillCase;
			boolean execute = false;
			if (!MMigrationStep.STEPTYPE_ApplicationDictionary.equals(step.getStepType())) {
				fillCase = "sql-registered";
			} else {
				MTable table = MTable.get(Env.getCtx(), step.getAD_Table_ID());
				Map<String, String> data = getXmlStepData(xmlStep);
				String recordKey = table == null ? null : getRecordCondition(table, step.getRecord_ID(), data);
				Boolean exists = recordKey == null ? null : DB.getSQLValueEx(null, "SELECT COUNT(*) FROM " + table.getTableName() + " WHERE " + recordKey) > 0;
				String createdKey = table == null ? null : table.getTableName().toLowerCase(Locale.ROOT) + "|" + recordKey;
				if (MMigrationStep.ACTION_Insert.equals(step.getAction())) {
					if (exists == null) {
						fillCase = "insert-unverified-registered";
					} else if (exists) {
						fillCase = "insert-exists-registered";
					} else if (ownDeletes.getOrDefault(table.getTableName().toLowerCase(Locale.ROOT) + "|" + step.getRecord_ID(), -1) > seqNo
							|| isDeletedByOtherMigration(table, step.getRecord_ID(), migration, key, xmlDeletes)) {
						fillCase = "insert-deleted-later-registered";
					} else if (!isTranslationParentPresent(table, step.getRecord_ID(), data, created)) {
						fillCase = "insert-translation-without-parent-registered";
					} else {
						fillCase = "insert-missing-executed";
						execute = true;
					}
				} else if (MMigrationStep.ACTION_Update.equals(step.getAction())) {
					if (createdKey != null && created.contains(createdKey)) {
						fillCase = "update-created-executed";
						execute = true;
					} else {
						fillCase = exists == null ? "update-unverified-registered"
							: exists ? "update-exists-registered" : "update-missing-registered";
					}
				} else if (createdKey != null && created.contains(createdKey)) {
					//	Defensive: a record inserted by this fill and deleted by the same XML is removed again
					fillCase = "delete-created-executed";
					execute = true;
				} else {
					fillCase = exists != null && exists ? "delete-record-exists-registered" : "delete-registered";
					if (exists != null && exists) {
						notes.add("step " + seqNo + " deletes " + table.getTableName() + " " + recordKey + " that still exists: not executed");
					}
				}
				if (execute) {
					try {
						step.apply();
					} catch (Exception e) {
						log.log(Level.SEVERE, "Fill of " + migration + " step " + seqNo + ": " + e.getLocalizedMessage());
					}
					step.load(null);
					if (MMigrationStep.STATUSCODE_Applied.equals(step.getStatusCode())) {
						if (MMigrationStep.ACTION_Insert.equals(step.getAction()) && createdKey != null) {
							created.add(createdKey);
						}
					} else {
						fillCase = fillCase.replace("-executed", "-failed");
						notes.add("step " + seqNo + " failed: " + step.getErrorMsg());
					}
				}
			}
			if (!execute) {
				registerStepAsApplied(step, fillCase);
			}
			cases.merge(fillCase, 1, Integer::sum);
			listener.filled(fillCase);
		}
		migration.load(null);
		migration.updateStatus();
		migration.saveEx();
		String summary = "Filled " + migration + ": " + cases + (notes.isEmpty() ? "" : " " + notes);
		boolean noteworthy = cases.keySet().stream().anyMatch(fillCase -> fillCase.endsWith("-executed") || fillCase.endsWith("-failed")
			|| fillCase.startsWith("delete-record-exists"));
		if (noteworthy) {
			warn(summary);
		} else {
			log.log(Level.INFO, summary);
		}
		return MMigration.STATUSCODE_Applied.equals(migration.getStatusCode());
	}

	/**
	 * Mark a step registered by the fill mode as applied without executing it
	 */
	private static void registerStepAsApplied(MMigrationStep step, String fillCase) {
		step.setStatusCode(MMigrationStep.STATUSCODE_Applied);
		step.setApply(MMigrationStep.APPLY_Rollback);
		step.setErrorMsg(null);
		String note = "Registered by the empty repair (fill) without executing (" + fillCase + ")";
		step.setComments(Util.isEmpty(step.getComments(), true) ? note : step.getComments() + "\n" + note);
		step.saveEx();
	}

	/**
	 * Values of the Data of an XML step (every PO), null for isNewNull
	 */
	private static Map<String, String> getXmlStepData(Element xmlStep) {
		Map<String, String> data = new HashMap<>();
		NodeList values = xmlStep.getElementsByTagName("Data");
		for (int i = 0; i < values.getLength(); i++) {
			Element value = (Element) values.item(i);
			data.put(value.getAttribute("Column"), "true".equals(value.getAttribute("isNewNull")) ? null : value.getTextContent());
		}
		return data;
	}

	/**
	 * SQL condition that finds the record of a step: its key when the table has one, else the parent columns (and
	 * AD_Language for translations) taken from the step data. Null when it can not be built.
	 */
	private static String getRecordCondition(MTable table, int recordId, Map<String, String> data) {
		String[] keys = table.getKeyColumns();
		if (keys != null && keys.length == 1 && recordId > 0) {
			return keys[0] + " = " + recordId;
		}
		List<String> columns = new ArrayList<>();
		for (MColumn column : table.getColumns(false)) {
			if (column.isParent()) {
				columns.add(column.getColumnName());
			}
		}
		if (table.getTableName().toLowerCase(Locale.ROOT).endsWith("_trl")
				&& columns.stream().noneMatch(column -> column.equalsIgnoreCase("AD_Language"))) {
			columns.add("AD_Language");
		}
		if (columns.isEmpty()) {
			return null;
		}
		List<String> conditions = new ArrayList<>();
		for (String column : columns) {
			String value = data.get(column);
			if (Util.isEmpty(value, true)) {
				return null;
			}
			conditions.add(column + " = " + (column.endsWith("_ID") && value.trim().matches("\\d+") ? value.trim() : DB.TO_STRING(value)));
		}
		return String.join(" AND ", conditions);
	}

	/**
	 * True when another migration deletes the record: an XML of the run or a registered delete step
	 */
	private static boolean isDeletedByOtherMigration(MTable table, int recordId, MMigration migration, String key, Map<String, Set<String>> xmlDeletes) {
		Set<String> deleters = xmlDeletes.getOrDefault(table.getTableName().toLowerCase(Locale.ROOT) + "|" + recordId, Set.of());
		if (deleters.stream().anyMatch(deleter -> !deleter.equals(key))) {
			return true;
		}
		return DB.getSQLValueEx(null, "SELECT COUNT(*) FROM AD_MigrationStep WHERE AD_Table_ID = ? AND Record_ID = ? AND Action = 'D' AND AD_Migration_ID <> ?",
			table.getAD_Table_ID(), recordId, migration.getAD_Migration_ID()) > 0;
	}

	/**
	 * A translation is inserted only when its parent record exists or was inserted by this fill
	 */
	private static boolean isTranslationParentPresent(MTable table, int recordId, Map<String, String> data, Set<String> created) {
		String tableName = table.getTableName();
		if (!tableName.toLowerCase(Locale.ROOT).endsWith("_trl")) {
			return true;
		}
		String parentTable = tableName.substring(0, tableName.length() - 4);
		String parentKey = parentTable + "_ID";
		int parentId = toInt(data.get(parentKey));
		if (parentId <= 0) {
			parentId = recordId;
		}
		if (parentId <= 0 || MTable.get(Env.getCtx(), parentTable) == null) {
			return true;
		}
		if (created.contains(parentTable.toLowerCase(Locale.ROOT) + "|" + parentKey + " = " + parentId)) {
			return true;
		}
		return DB.getSQLValueEx(null, "SELECT COUNT(*) FROM " + parentTable + " WHERE " + parentKey + " = ?", parentId) > 0;
	}

	/**
	 * SeqNo of the Applied steps of a migration whose registered content differs from its XML step (type, action,
	 * table, record and data, or SQL), plus the registered steps no longer in the XML (logged: they can not be re-created)
	 */
	private static Set<Integer> getChangedSeqNos(MMigration migration, Element xmlMigration) {
		Map<Integer, String> xmlSignatures = new HashMap<>();
		NodeList xmlSteps = xmlMigration.getElementsByTagName("Step");
		for (int i = 0; i < xmlSteps.getLength(); i++) {
			Element xmlStep = (Element) xmlSteps.item(i);
			xmlSignatures.put(Integer.parseInt(xmlStep.getAttribute("SeqNo").trim()), getXmlStepSignature(xmlStep));
		}
		Set<Integer> changed = new TreeSet<>();
		Set<Integer> notInXml = new TreeSet<>();
		List<MMigrationStep> steps = new Query(Env.getCtx(), I_AD_MigrationStep.Table_Name, I_AD_MigrationStep.COLUMNNAME_AD_Migration_ID + " = ?", null)
			.setParameters(migration.getAD_Migration_ID())
			.list();
		for (MMigrationStep step : steps) {
			if (!MMigrationStep.STATUSCODE_Applied.equals(step.getStatusCode())) {
				continue;
			}
			String xmlSignature = xmlSignatures.get(step.getSeqNo());
			if (xmlSignature == null) {
				notInXml.add(step.getSeqNo());
			} else if (!xmlSignature.equals(getStepSignature(step))) {
				changed.add(step.getSeqNo());
			}
		}
		if (!notInXml.isEmpty()) {
			log.log(Level.WARNING, "Applied " + migration + " has applied steps that are no longer in its XML (not rolled back): " + notInXml);
		}
		return changed;
	}

	/**
	 * Content of an XML step, as MMigrationStep.fromXmlNode registers it
	 */
	private static String getXmlStepSignature(Element xmlStep) {
		String stepType = xmlStep.getAttribute("StepType");
		StringBuilder signature = new StringBuilder(stepType);
		if (MMigrationStep.STEPTYPE_ApplicationDictionary.equals(stepType)) {
			String action = "";
			String tableId = "";
			String recordId = "";
			Map<Integer, String> values = new TreeMap<>();
			NodeList pos = xmlStep.getElementsByTagName("PO");
			for (int i = 0; i < pos.getLength(); i++) {
				Element po = (Element) pos.item(i);
				action = po.getAttribute("Action");
				tableId = po.getAttribute("AD_Table_ID").trim();
				recordId = po.getAttribute("Record_ID").trim();
				NodeList data = po.getElementsByTagName("Data");
				for (int j = 0; j < data.getLength(); j++) {
					Element value = (Element) data.item(j);
					boolean isNull = "true".equals(value.getAttribute("isNewNull"));
					values.put(toInt(value.getAttribute("AD_Column_ID")), getDataSignature(isNull, value.getTextContent()));
				}
			}
			signature.append('|').append(action).append('|').append(toInt(tableId)).append('|').append(toInt(recordId)).append('|').append(values);
		} else if (MMigrationStep.STEPTYPE_SQLStatement.equals(stepType)) {
			Node sql = xmlStep.getElementsByTagName("SQLStatement").item(0);
			signature.append('|').append(xmlStep.getAttribute("DBType")).append('|').append(sql == null ? "" : sql.getTextContent().trim());
		}
		return signature.toString();
	}

	/**
	 * Content of a registered step, comparable with {@link #getXmlStepSignature(Element)}
	 */
	private static String getStepSignature(MMigrationStep step) {
		StringBuilder signature = new StringBuilder(step.getStepType());
		if (MMigrationStep.STEPTYPE_ApplicationDictionary.equals(step.getStepType())) {
			Map<Integer, String> values = new TreeMap<>();
			new Query(Env.getCtx(), I_AD_MigrationData.Table_Name, I_AD_MigrationData.COLUMNNAME_AD_MigrationStep_ID + " = ?", null)
				.setParameters(step.getAD_MigrationStep_ID())
				.<MMigrationData>list()
				.forEach(data -> values.put(data.getAD_Column_ID(), getDataSignature(data.isNewNull(), data.getNewValue())));
			signature.append('|').append(step.getAction()).append('|').append(step.getAD_Table_ID()).append('|').append(step.getRecord_ID()).append('|').append(values);
		} else if (MMigrationStep.STEPTYPE_SQLStatement.equals(step.getStepType())) {
			signature.append('|').append(step.getDBType()).append('|').append(step.getSQLStatement() == null ? "" : step.getSQLStatement().trim());
		}
		return signature.toString();
	}

	/**
	 * Integer of an XML attribute, 0 when it is empty or not numeric (like an unset ID)
	 */
	private static int toInt(String value) {
		try {
			return Util.isEmpty(value, true) ? 0 : Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static String getDataSignature(boolean isNull, String value) {
		return isNull ? "<null>" : (value == null ? "" : value);
	}

	/**
	 * Re-create from the XML the steps that are not applied (or broken), plus the applied ones of forceSeqNos (their XML
	 * changed), and apply them in order. With skipMissingSteps the XML steps that are not registered are not created
	 * @return true when the migration ends applied
	 */
	private static boolean repairMigration(MMigration migration, Element xmlMigration, Set<Integer> forceSeqNos, boolean skipMissingSteps) {
		Map<Integer, MMigrationStep> currentSteps = new HashMap<>();
		new Query(Env.getCtx(), I_AD_MigrationStep.Table_Name, I_AD_MigrationStep.COLUMNNAME_AD_Migration_ID + " = ?", null)
			.setParameters(migration.getAD_Migration_ID())
			.<MMigrationStep>list()
			.forEach(step -> currentSteps.put(step.getSeqNo(), step));
		NodeList xmlSteps = xmlMigration.getElementsByTagName("Step");
		Set<Integer> xmlSeqNos = new HashSet<>();
		int recreated = 0;
		for (int i = 0; i < xmlSteps.getLength(); i++) {
			Node xmlStep = xmlSteps.item(i);
			int seqNo = Integer.parseInt(((Element) xmlStep).getAttribute("SeqNo").trim());
			xmlSeqNos.add(seqNo);
			MMigrationStep step = currentSteps.get(seqNo);
			if (step != null && MMigrationStep.STATUSCODE_Applied.equals(step.getStatusCode()) && !isBrokenStep(step)
					&& !forceSeqNos.contains(seqNo)) {
				continue;
			}
			if (step == null && skipMissingSteps) {
				continue;
			}
			if (step != null) {
				deleteStep(step);
			}
			MMigrationStep.fromXmlNode(migration, xmlStep);
			recreated++;
		}
		//	Steps no longer in the XML that were never applied
		for (MMigrationStep step : currentSteps.values()) {
			if (!xmlSeqNos.contains(step.getSeqNo()) && !MMigrationStep.STATUSCODE_Applied.equals(step.getStatusCode())) {
				deleteStep(step);
			}
		}
		//	Apply pending steps in order; stop at the first failure (next steps may depend on it)
		List<MMigrationStep> toApply = new Query(Env.getCtx(), I_AD_MigrationStep.Table_Name,
				I_AD_MigrationStep.COLUMNNAME_AD_Migration_ID + " = ? AND " + I_AD_MigrationStep.COLUMNNAME_StatusCode + " <> ?", null)
			.setParameters(migration.getAD_Migration_ID(), MMigrationStep.STATUSCODE_Applied)
			.setOrderBy(I_AD_MigrationStep.COLUMNNAME_SeqNo)
			.list();
		String failure = null;
		for (MMigrationStep step : toApply) {
			try {
				step.apply();
			} catch (Exception e) {
				failure = step + ": " + e.getLocalizedMessage();
				break;
			}
			if (!MMigrationStep.STATUSCODE_Applied.equals(step.getStatusCode())) {
				failure = step + ": " + step.getErrorMsg();
				break;
			}
		}
		migration.load(null);
		migration.updateStatus();
		migration.saveEx();
		if (failure != null) {
			log.log(Level.SEVERE, "Repair of " + migration + " (re-created steps=" + recreated + ") failed at " + failure);
			return false;
		}
		log.log(Level.INFO, "Repaired " + migration + ": re-created steps=" + recreated + " applied steps=" + toApply.size());
		return MMigration.STATUSCODE_Applied.equals(migration.getStatusCode());
	}
}
