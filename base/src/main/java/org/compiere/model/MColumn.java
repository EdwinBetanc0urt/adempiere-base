/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2006 ComPiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * ComPiere, Inc., 2620 Augustine Dr. #245, Santa Clara, CA 95054, USA        *
 * or via info@compiere.org or http://www.compiere.org/license.html           *
 *****************************************************************************/
package org.compiere.model;

import org.adempiere.core.domains.models.I_AD_Column;
import org.adempiere.core.domains.models.I_AD_Table;
import org.adempiere.core.domains.models.X_AD_Column;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.exceptions.DBException;
import org.compiere.db.DatabaseColumn;
import org.compiere.util.CCache;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Trx;
import org.compiere.util.Util;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;

/**
 *	Persistent Column Model
 *	
 *  @author Jorg Janke
 *  @author victor.perez@e-evolution.com, www.e-evolution.com
 *  	<li>FR [ 3426134 ] Add the Reference ,FieldLength, Reference Value
 * 		https://sourceforge.net/tracker/?func=detail&aid=3426134&group_id=176962&atid=879335
 * 		<li> Add method that valid if a column is encrypted
 *  @version $Id: MColumn.java,v 1.6 2006/08/09 05:23:49 jjanke Exp $
 *  @author Yamel Senih, ysenih@erpcya.com, ERPCyA http://www.erpcya.com
 *  	<li> BR [ 9223372036854775807 ] Lookup for search view not show button
 *  	<li> Add default length to Yes No Display Type
 *  	@see https://adempiere.atlassian.net/browse/ADEMPIERE-447
 *  	<li> BR [ 185 ] Fixed error with validation in beforeSave method for MColumn 
 *  	@see https://github.com/adempiere/adempiere/issues/185
 *  	<a href="https://github.com/adempiere/adempiere/issues/655">
 * 		@see FR [ 655 ] Bad validation for sequence of identifier columns</a>
 * 		<a href="https://github.com/adempiere/adempiere/issues/1072">
 * 		@see BR [ 1072 ] Synchronize Column is unnecessary when it is not apply for DB</a>
 * 		<a href="https://github.com/adempiere/adempiere/issues/922">
 * 		@see FR [ 922 ] Is Allow Copy in model</a>
 *  @author mckayERP www.mckayERP.com
 *  	<li> FR [ <a href="https://github.com/adempiere/adempiere/issues/213">#213</a> ] Support for application dictionary changes 
 *  		 and configurable automatic syncing with the database
 *  @author Edwin Betancourt EdwinBetanc0ut@outlook.com
 *  	<li> <a href="https://github.com/adempiere/adempiere/issues/3363">
 * 		@see BR [ 3363 ] Length in 0 of column, prevents to register values in that column</a>
 */
public class MColumn extends X_AD_Column
{


	/**
	 * 
	 */
	private static final long serialVersionUID = 3455817869952578951L;

	/**
	 * A system configuration entry that can be used to turn off the 
	 * database auto sync which defaults to on ('Y').  Set the value to something
	 * other than 'Y' to disable the autosync.
	 */
	public static final String SYSCONFIG_DATABASE_AUTO_SYNC="DATABASE_AUTO_SYNC";
	/**	Default value for the current time, in Oracle notation (it is converted for every database)	*/
	private static final String SQL_CURRENT_TIME = "SYSDATE";
	/**	Default values of the dictionary that mean the current time	*/
	private static final List<String> CURRENT_TIME_VALUES = List.of("SYSDATE", "NOW()", "CURRENT_TIMESTAMP", "CURRENT_DATE", "GETDATE()");

	public static final String MSG_CannotSyncVirtualColumn = "@MColumn_CannotSyncVirtualColumn@";
	public static final String MSG_CannotSyncView = "@MColumn_CannotSyncView@";
	public static final String MSG_SyncErrorColumnAlreadyExists = "@MColumn_SyncError_ColumnWithThatNameAlreadyExists@";
	public static final String MSG_NoSQLNOChangesMade = "@MColumn_NoSQLNoChangesMade@";  
	public static final String MSG_ColumnAlreadyExists = "@MColumn_ColumnAlreadyExists@";
	public static final String MSG_ErrorSyncingColumn = "@MColumn_SyncError@";
	public static final String MSG_ColumnPartOfKeyButNotKeyOrParentInAD = "@MColumn_ColumnPartOfKeyConstraintButIsNotAKeyOrParentLink@";
	public static final String MSG_ColumnDoesNotExistAndWillBeAdded = "@MColumn_ColumnDoesNotExistAndWillBeAdded@";
	public static final String MSG_ColumnNameChanged = "@MColumn_ColumnNameChanged@";
	public static final String MSG_DataTypeChanged = "@MColumn_ColumnDataTypeChanged@";
	public static final String MSG_ManadatoryValueChanged = "@MColumn_ColumnMandatorySettingChanged@";
	public static final String MSG_DefaultValueChanged = "@MColumn_ColumnDefaultValueChanged@";
	public static final String MSG_SQLSuccessfullyApplied = "@MColumn_ChangesSuccessfullyApplied@";
	
	/**
     * Get if id column is Encrypted
     * @param columnId
     * @return true or false
     */
    public static boolean isEncrypted (int columnId)
    {
        final String sql = "SELECT IsEncrypted FROM AD_Column WHERE AD_Column_ID = ?";
        return "Y".equals(DB.getSQLValueString(null , sql , columnId));
    }

	/**
	 * Set default base on AD_Element FR [ 3426134 ]
	 * @param ctx context
	 * @param column AD Column
	 * @param trxName transaction Name
	 * @return I_AD_Column
	 */
	public static I_AD_Column setAD_Column(Properties ctx ,I_AD_Column column , String trxName)
	{
		MTable table = (MTable) column.getAD_Table();
		M_Element element =  new M_Element(ctx, column.getAD_Element_ID() , trxName);
		if(element.getAD_Reference_ID() == DisplayType.ID)
		{
			String columnName = table.getTableName()+"_ID";
            String tableDir = element.getColumnName().replace("_ID", "");
			if(!columnName.equals(element.getColumnName()) && MTable.getTable_ID(tableDir) > 0)
			{
				column.setAD_Reference_ID(DisplayType.TableDir);
			}
		}

		String entityType = column.getAD_Table().getEntityType();
		if (entityType == null)
			throw  new AdempiereException("@EntityType@ @@AD_Table_ID@ @NotFound@");

		if(!MTable.ENTITYTYPE_Dictionary.equals(entityType))
			column.setEntityType(entityType);
		
		if(column.getColumnName() == null || column.getColumnName().length() <= 0)
			column.setColumnName(element.getColumnName());	
		if(column.getFieldLength() <= 0 )
			column.setFieldLength(element.getFieldLength());
		if(column.getAD_Reference_ID() <= 0)	
			column.setAD_Reference_ID(element.getAD_Reference_ID());
		if(column.getAD_Reference_Value_ID() <= 0)
			column.setAD_Reference_Value_ID(element.getAD_Reference_Value_ID());
		if(column.getName() == null || column.getName().length() <= 0)
			column.setName(element.getName());
		if(column.getDescription() == null || column.getDescription().length() <= 0)
			column.setDescription(element.getDescription());
		if(column.getHelp() == null || column.getHelp().length() <= 0)
			column.setHelp(element.getHelp());
		return column;	
	}
	/**
	 * 	Get MColumn from Cache
	 *	@param ctx context
	 * 	@param AD_Column_ID id
	 *	@return MColumn
	 */
	public static MColumn get (Properties ctx, int AD_Column_ID)
	{
		Integer key = Integer.valueOf(AD_Column_ID);
		MColumn retValue = (MColumn) s_cache.get (key);
		if (retValue != null)
			return retValue;
		retValue = new MColumn (ctx, AD_Column_ID, null);
		if (retValue.get_ID () != 0)
			s_cache.put (key, retValue);
		return retValue;
	}	//	get

	/**
	 * 	Get Column Name
	 *	@param ctx context
	 *	@param AD_Column_ID id
	 *	@return Column Name or null
	 */
	public static String getColumnName (Properties ctx, int AD_Column_ID)
	{
		MColumn col = MColumn.get(ctx, AD_Column_ID);
		if (col.get_ID() == 0)
			return null;
		return col.getColumnName();
	}	//	getColumnName
	
	/**	Cache						*/
	private static CCache<Integer,MColumn>	s_cache	= new CCache<Integer,MColumn>("AD_Column", 20);
	
	/**	Static Logger	*/
	private static CLogger	s_log	= CLogger.getCLogger (MColumn.class);

	/** A flag used to indicate that the column is being added to a new table. */
	private boolean isNewTable = false;
	
	/**************************************************************************
	 * 	Standard Constructor
	 *	@param ctx context
	 *	@param AD_Column_ID
	 *	@param trxName transaction
	 */
	public MColumn(Properties ctx, int AD_Column_ID, String trxName)
	{
		super (ctx, AD_Column_ID, trxName);
		if (AD_Column_ID == 0)
		{
		//	setAD_Element_ID (0);
		//	setAD_Reference_ID (0);
		//	setColumnName (null);
		//	setName (null);
		//	setEntityType (null);	// U
			setIsAlwaysUpdateable (false);	// N
			setIsEncrypted (false);
			setIsIdentifier (false);
			setIsKey (false);
			setIsMandatory (false);
			setIsParent (false);
			setIsSelectionColumn (false);
			setIsTranslated (false);
			setIsUpdateable (true);	// Y
			setVersion (Env.ZERO);
		}
	}	//	MColumn

	/**
	 * 	Load Constructor
	 *	@param ctx context
	 *	@param rs result set
	 *	@param trxName transaction
	 */
	public MColumn(Properties ctx, ResultSet rs, String trxName)
	{
		super(ctx, rs, trxName);
	}	//	MColumn
	
	/**
	 * 	Parent Constructor
	 *	@param parent table
	 */
	public MColumn(MTable parent)
	{
		this (parent.getCtx(), 0, parent.get_TrxName());
		setClientOrg(parent);
		setAD_Table_ID (parent.getAD_Table_ID());
		setEntityType(parent.getEntityType());
	}	//	MColumn
	

	/**
	 * create new column FR [ 3426134 ]
	 * @param parent
	 * @param columnName
	 * @param AD_Element_ID
	 * @param length
	 * @param AD_Reference
	 * @param defaultValue
	 */
	public MColumn(MTable parent, String columnName, int length , int AD_Reference , String defaultValue)
	{
		this (parent.getCtx(), 0, parent.get_TrxName());
		setClientOrg(parent);
		setAD_Table_ID (parent.getAD_Table_ID());
		setEntityType(parent.getEntityType());
		setColumnName(columnName);	
		M_Element AD_Element = M_Element.get(getCtx(),columnName);
		if(AD_Element != null )
		{	
			setAD_Element_ID(AD_Element.get_ID());
		}	
		setName(columnName);
		setIsActive(true);
		setVersion(Env.ONE);
		setIsMandatory(true);
		setIsAllowLogging(true);
		setFieldLength(length);
		setAD_Reference_ID(AD_Reference);
		setDefaultValue(defaultValue);
		setUpdateable(false);
	}	//	MColumn
	
	/**
	 * 	Is Standard Column
	 *	@return true for AD_Client_ID, etc.
	 */
	public boolean isStandardColumn()
	{
		String columnName = getColumnName();
		if (columnName.equals("AD_Client_ID") 
			|| columnName.equals("AD_Org_ID")
			|| columnName.equals("IsActive")
			|| columnName.startsWith("Created")
			|| columnName.startsWith("Updated") )
			return true;
		
		return false;
	}	//	isStandardColumn
	
	/**
	 * 	Is Virtual Column
	 *	@return true if virtual column
	 */
	public boolean isVirtualColumn()
	{
		String s = getColumnSQL();
		return s != null && s.length() > 0;
	}	//	isVirtualColumn
	
	/**
	 * 	Is the Column Encrypted?
	 *	@return true if encrypted
	 */
	public boolean isEncrypted()
	{
		String s = getIsEncrypted();
		return "Y".equals(s);
	}	//	isEncrypted
	
	/**
	 * 	Set Encrypted
	 *	@param IsEncrypted encrypted
	 */
	public void setIsEncrypted (boolean IsEncrypted)
	{
		setIsEncrypted (IsEncrypted ? "Y" : "N");
	}	//	setIsEncrypted
	
	/**
	 * 	Before Save
	 *	@param newRecord new
	 *	@return true
	 */
	protected boolean beforeSave (boolean newRecord)
	{
		//set column default based in element when is a new column FR [ 3426134 ]
		if(newRecord) {
			if(!isDirectLoad()) {
				setAD_Column(getCtx(), this, get_TrxName());
				//Create Document No or Value sequence
				if ("DocumentNo".equals(getColumnName()) || !isDirectLoad() && "Value".equals(getColumnName())) {
					String tableName = MTable.getTableName(getCtx(), getAD_Table_ID());
					final String whereClause = MSequence.COLUMNNAME_AD_Client_ID + "=? AND " + MSequence.COLUMNNAME_Name + "=? ";
					//	Sequence for DocumentNo/Value
					Arrays.stream(MClient.getAll(getCtx())).forEach( client -> {
						MSequence sequence = new Query(getCtx(), MSequence.Table_Name, whereClause, get_TrxName())
								.setParameters(client.getAD_Client_ID() , MSequence.PREFIX_DOCSEQ + tableName )
								.first();
						if (sequence == null || sequence.getAD_Sequence_ID() <= 0) {
							sequence = new MSequence(getCtx(), client.getAD_Client_ID(), tableName , get_TrxName());
							sequence.saveEx();
						}
					});
				}
				setIsAllowCopy(MColumn.isAllowCopy(getColumnName(), getAD_Reference_ID()));
			}
		} else {
			//	Set field Length
			setFieldLength(DisplayType.getDBDataLength(this));
		}
		
		//	BR [ 9223372036854775807 ]
		//  Skip the validation if this is a Direct Load (from a migration) or the Element is changing.
		//  TODO This may cause problems with packin - the table may not be visible causing validLookup to
		//  throw an exception
		if (!isDirectLoad() 
		    && (this.get_Value(MColumn.COLUMNNAME_AD_Element_ID).equals(get_ValueOld(MColumn.COLUMNNAME_AD_Element_ID))))
			validLookup(getColumnName(), getAD_Reference_ID(), getAD_Reference_Value_ID());
		//	Virtual Column
		if (isVirtualColumn())
		{
			if (isMandatory())
				setIsMandatory(false);
			if (isUpdateable())
				setIsUpdateable(false);
		}
		//	Updateable
		if (isParent() || isKey())
			setIsUpdateable(false);
		if (isAlwaysUpdateable() && !isUpdateable())
			setIsAlwaysUpdateable(false);
		//	Encrypted
		if (isEncrypted()) 
		{
			int dt = getAD_Reference_ID();
			if (isKey() || isParent() || isStandardColumn()
				|| isVirtualColumn() || isIdentifier() || isTranslated()
				|| DisplayType.isLookup(dt) || DisplayType.isLOB(dt)
				|| "DocumentNo".equalsIgnoreCase(getColumnName())
				|| "Value".equalsIgnoreCase(getColumnName())
				|| "Name".equalsIgnoreCase(getColumnName()))
			{
				log.warning("Encryption not sensible - " + getColumnName());
				setIsEncrypted(false);
			}
		}	
		
		//	Sync Terminology
		if ((newRecord || is_ValueChanged ("AD_Element_ID")) 
			&& getAD_Element_ID() != 0)
		{
			M_Element element = new M_Element (getCtx(), getAD_Element_ID(), get_TrxName());
			if(element.is_new()) {
				throw new AdempiereException("@AD_Element_ID@ " + getAD_Element_ID () + " @NotFound@");
			}
			setColumnName (element.getColumnName());
			setName (element.getName());
			setDescription (element.getDescription());
			setHelp (element.getHelp());
		}
		
		//  In beforeSave, determine if a sync of the database is required.
		//  The sync is performed in the after save or via a process.  
		//  To not duplicate columns on name change when syncing by a process,
		//  a copy of the old name is required, if it changed.
		//  Important: Can't call getAD_Table() if we just made a change to AD_Table
		//  so test for the table ID before testing getAD_Table().isView()
		if (!isVirtualColumn() 
			&& (get_Table_ID() == I_AD_Table.Table_ID || get_Table_ID() == I_AD_Column.Table_ID || !this.getAD_Table().isView()) 
			&& !isDirectLoad()
				&& (newRecord  
				|| is_ValueChanged(MColumn.COLUMNNAME_ColumnName)
				|| is_ValueChanged(MColumn.COLUMNNAME_AD_Reference_ID)
				|| is_ValueChanged(MColumn.COLUMNNAME_FieldLength)
				|| is_ValueChanged(MColumn.COLUMNNAME_IsMandatory)
				|| is_ValueChanged(MColumn.COLUMNNAME_IsKey)
				|| is_ValueChanged(MColumn.COLUMNNAME_DefaultValue)
				|| is_ValueChanged(MColumn.COLUMNNAME_ColumnSQL)
				|| is_ValueChanged(MColumn.COLUMNNAME_IsParent))) 
		{
			if (isRequiresSync())
			{
				// We already have a change prepared.
				if (getColumnName().equals(getNameOldValue()))
				{
					//  We had a change ready and the user has changed the name back
					//  to what it was.  We can cancel the name change but we can't cancel
					//  the sync as the other columns may have changed.
					setNameOldValue(null);

				}
			}
			else
			{
				setRequiresSync(true);
				setNameOldValue((String) this.get_ValueOld(MColumn.COLUMNNAME_ColumnName));
			}
		}

		return true;
	}	//	beforeSave
	
	/**
	 * Verify if is a lookup valid
	 * @param p_ColumnName
	 * @param p_AD_Reference_ID
	 * @param p_AD_Reference_Value_ID
	 * @return
	 */
	public static void validLookup(String p_ColumnName, int p_AD_Reference_ID, int p_AD_Reference_Value_ID) {

		//	Valid 
		if(p_ColumnName == null
				||p_ColumnName.trim().length() == 0
				|| !DisplayType.isLookup(p_AD_Reference_ID)) {
			return;
		} else {
			String m_TableName = p_ColumnName.replace("_ID", "");
			//	BR [ 185 ]
			if(p_AD_Reference_ID == DisplayType.TableDir) {
				if(!p_ColumnName.endsWith("_ID"))
					throw new AdempiereException("@Reference@ @of@ @ColumnName@ @NotValid@");
				//	Valid Table
				MTable table = MTable.get(Env.getCtx(), m_TableName);
				//	Valid Exists table
				if(table == null)
					throw new AdempiereException("@AD_Table_ID@ @NotFound@");
			} else if(p_AD_Reference_ID == DisplayType.Table
					|| p_AD_Reference_ID == DisplayType.Search) {
				if(p_AD_Reference_Value_ID == 0
						&& !M_Element.isLookupColumnName(p_ColumnName, p_AD_Reference_ID))
					throw new AdempiereException("@AD_Reference_Value_ID@ @IsMandatory@");
			} else if(p_AD_Reference_ID == DisplayType.List) {
				if(p_AD_Reference_Value_ID == 0) {
					throw new AdempiereException("@AD_Reference_Value_ID@ @IsMandatory@");
				}
			}
		}
	}
	
	/**
	 * 	After Save
	 *	@param newRecord new
	 *	@param success success
	 *	@return success
	 */
	protected boolean afterSave (boolean newRecord, boolean success)
	{
		//  #213 - AutoSync - check if we should auto-sync the column and table.
		//  Autosync is controlled by a System Config entry.  The other sync 
		//  options are to use the button in the Column tab or the Table and Column
		//  window or the Sync All Tables and Columns process in the Application
		//  Dictionary window.
		if (isRequiresSync() && isAutoSync())
		{

			syncDatabase();
					
		}
		
		//	Update Fields
		if (!newRecord)
		{
			if (   is_ValueChanged(MColumn.COLUMNNAME_Name)
				|| is_ValueChanged(MColumn.COLUMNNAME_Description)
				|| is_ValueChanged(MColumn.COLUMNNAME_Help)
				) {
				StringBuffer whereClause = new StringBuffer("AD_Column_ID=? ")
												.append(" AND IsCentrallyMaintained=? ");
				List<Object> parameters = new ArrayList<>();
				parameters.add(this.getAD_Column_ID());
				parameters.add(true);
				List<MField> fields = new Query(getCtx(), MField.Table_Name, whereClause.toString(), get_TrxName())
						.setParameters(parameters)
						.list();
				int no = 0;
				for (MField field: fields)
				{
					field.setName(getName());
					field.setDescription(getDescription());
					field.setHelp(getHelp());
					field.saveEx();
					no++;
				}
				//	
				log.fine("afterSave - Fields updated #" + no);
			}
		}
		return success;
	}	//	afterSave
	
	/**
	 *  Get SQL Add command, a series of separated SQL statements that will add 
	 *  this column to the given table. Adding a new primary key to a table with 
	 *  existing records through this method may cause errors and should be done
	 *  in stages to add the column, set the key values and finally apply the 
	 *  constraint.    
	 *  
	 *	@param table the target table
	 *	@return sql
	 */
	public String getSQLAdd (MTable table)
	{
		if ( isVirtualColumn() )
			return null;
		
		StringBuffer sql = null;
		
		//  #213 - enable autosync
		//  If the table is new or the column can be null, it can be added with a single statement
		//  A default with blanks or a function can not be in the same statement: the conversion to PostgreSQL would quote it
		String columnDefault = getDefaultValueSQL();
		boolean isInlineDefault = !columnDefault.contains(" ") && !columnDefault.equals(SQL_CURRENT_TIME);
		if ((!isMandatory() && isInlineDefault) || isNewTable) {
			sql = new StringBuffer ("ALTER TABLE ")
				.append(table.getTableName())
				.append(" ADD ").append(getSQLDDL());
			if (!Util.isEmpty(getConstraint(table.getTableName()), true)) {
				sql.append(DB.SQLSTATEMENT_SEPARATOR);
			}
		}
		else { // (isMandatory() || !isInlineDefault) && !isNewTable
			//  If the table is not new (it has existing records) and the column is mandatory
			//  then the new column values should be set to the defaults in the existing 
			//  records.  This takes three statements:
			//   1. Add the column to the table
			//   2. Set the default value in all records
			//   3. Make the column mandatory
			
			// SQL to add the column
			sql = new StringBuffer ("ALTER TABLE ")
				.append(table.getTableName())
				.append(" ADD ").append(getColumnName())
				.append(" ").append(getSQLDataType());
				//	Inline Constraint
				if (getAD_Reference_ID() == DisplayType.YesNo)
					sql.append(" CHECK (").append(getColumnName()).append(" IN ('Y','N'))");
			sql.append(DB.SQLSTATEMENT_SEPARATOR);
			boolean isOracle = DB.isOracle();
			String alterColumn= isOracle ? " MODIFY " : " ALTER COLUMN ";
			String setColumnData = isOracle ?  "": " SET";
			//  Set the default value for new records
			String defaultValue = getDefaultValueSQL();
			sql.append("ALTER TABLE ")
			.append(table.getTableName())
			.append(alterColumn).append(getColumnName())
			.append(setColumnData).append(" DEFAULT ").append(defaultValue)
			.append(DB.SQLSTATEMENT_SEPARATOR);

			//  Set the default value in all existing records
			if (defaultValue != null && defaultValue.length() > 0 && !defaultValue.equals("NULL"))
			{
				StringBuffer sqlSet = new StringBuffer("UPDATE ")
					.append(table.getTableName())
					.append(" SET ").append(getColumnName())
					.append("=").append(defaultValue)
					.append(" WHERE ").append(getColumnName()).append(" IS NULL");
				sql.append(sqlSet).append(DB.SQLSTATEMENT_SEPARATOR);
			}

			//  Set the column to Not Null - makes it mandatory
			if (isMandatory()) {
				sql.append("ALTER TABLE ")
				.append(table.getTableName())
				.append(alterColumn).append(getColumnName())
				.append(setColumnData).append(" NOT NULL")
				.append(DB.SQLSTATEMENT_SEPARATOR);
			}

		}

		//  Finally, add the constraint, if any.  The constraints should 
		//  only apply to primary keys.  Note that adding a new primary 
		//  key column to a table with existing records will likely require 
		//  some manual effort to define the key values before the constraint
		//  can be applied.
		String constraint = getConstraint(table.getTableName());
		if (constraint != null && constraint.length() > 0) {
			sql.append("ALTER TABLE ")
			.append(table.getTableName())
			.append(" ADD ").append(constraint);
		}

		return sql.toString();
	}	//	getSQLAdd

	/**
	 * 	Get SQL DDL
	 *	@return columnName datataype ..
	 */
	public String getSQLDDL()
	{
		if (isVirtualColumn())
			return null;
		
		StringBuffer sql = new StringBuffer (getColumnName())
			.append(" ").append(getSQLDataType());

		//	Default
			sql.append(" DEFAULT ").append(getDefaultValueSQL());

		//	Inline Constraint
		if (getAD_Reference_ID() == DisplayType.YesNo)
			sql.append(" CHECK (").append(getColumnName()).append(" IN ('Y','N'))");

		//	Null
		if (isMandatory())
			sql.append(" NOT NULL");
		return sql.toString();
	}	//	getSQLDDL	
	
	/**
	 * Get a string representing the default value of this column for use in 
	 * sql statements
	 * @return a string suitable for use as a default value in an SQL statement
	 */
	private String getDefaultValueSQL() {
		String defaultValue = getDatabaseDefaultValue();
		return defaultValue == null ? "NULL" : defaultValue;
	}

	/**
	 * Get the default value of the dictionary as a SQL expression valid for the data type of the column
	 * @return SQL expression ("NULL" when the dictionary asks for no value) or null when the dictionary does not define a
	 * value for the database: it is empty, it depends on the context (@AD_Org_ID@, @SQL=...) or it is not valid for the data type
	 */
	private String getDatabaseDefaultValue() {
		String defaultValue = getDefaultValue();
		if (Util.isEmpty(defaultValue, true)
				|| defaultValue.indexOf('@') != -1		//	no variables
				|| defaultValue.startsWith("#")) {		//	no context - eg. #AD_Client_ID
			return null;
		}
		String value = defaultValue.trim();
		if (value.equalsIgnoreCase("NULL")
				|| (DisplayType.isID(getAD_Reference_ID()) && value.equals("-1"))) {	// not for ID's with default -1
			return "NULL";
		}
		boolean isQuoted = value.length() >= 2 && value.startsWith("'") && value.endsWith("'");
		if (isQuoted) {
			value = value.substring(1, value.length() - 1).replace("''", "'");
		}
		//	The data type decides the format of the value, not the reference: a Table reference can be a text
		String dataType = getSQLDataType().toUpperCase();
		if (dataType.startsWith("NUMBER")) {
			try {
				return new BigDecimal(value.trim()).toPlainString();
			} catch (NumberFormatException e) {
				return null;
			}
		}
		if (dataType.startsWith("DATE")) {
			if (!isQuoted && CURRENT_TIME_VALUES.contains(value.toUpperCase())) {
				return SQL_CURRENT_TIME;
			}
			return value.matches("\\d{4}-\\d{2}-\\d{2}.*") ? DB.TO_STRING(value) : null;
		}
		if (dataType.startsWith("TEXT[")) {
			return value.startsWith("{") && value.endsWith("}") ? DB.TO_STRING(value) : null;
		}
		if (dataType.startsWith("BLOB")) {
			return null;
		}
		//	Text
		if (value.isEmpty()) {
			return "NULL";
		}
		int length = dataType.contains("(") ? Integer.parseInt(dataType.replaceAll("\\D+\\d*\\((\\d+)\\)", "$1")) : 0;
		if (length > 0 && value.length() > length) {
			return null;
		}
		return DB.TO_STRING(value);
	}

	/**
	 * The dictionary has a fixed default value that can not be stored in the database (e.g. a text for a number)
	 */
	public boolean isDefaultValueNotValid() {
		String defaultValue = getDefaultValue();
		return !Util.isEmpty(defaultValue, true)
				&& defaultValue.indexOf('@') == -1
				&& !defaultValue.startsWith("#")
				&& getDatabaseDefaultValue() == null;
	}

	/**	Primary key of the table by itself, or by the name convention	*/
	private boolean isTableKey(MTable table) {
		return isKey() || getColumnName().equals(table.getTableName() + "_ID");
	}

	/**
	 * Get the type the column of the database must be changed to
	 * @return type in Oracle notation or null when there is nothing to change
	 */
	private String getRequiredType(DatabaseColumn current) {
		//	They refer to a text key, longer than the length that most of the columns have in the dictionary: they only grow
		if ((getColumnName().equals("EntityType") || getColumnName().equals("AD_Language"))
				&& current.isCharacter() && current.getSize() >= getFieldLength()) {
			return null;
		}
		return current.getRequiredType(getSQLDataType());
	}

	/**
	 * The default value of the database must be changed.
	 * Only a value defined by the dictionary is compared: a default that only exists in the database (now() in Created)
	 * is used by the SQL inserts and is kept.
	 */
	private boolean isDefaultChanged(MTable table, DatabaseColumn current) {
		String defaultValue = getDatabaseDefaultValue();
		return defaultValue != null && !isTableKey(table) && !current.isSameDefault(defaultValue);
	}

	/**	The mandatory option of the database must be changed (a column of the primary key is always not null)	*/
	private boolean isMandatoryChanged(DatabaseColumn current) {
		return isMandatory() != current.isNotNull() && !current.isPrimaryKey();
	}

	/**
	 * Compare the dictionary with the column of the database: data type, size, mandatory and default value
	 * @param table
	 * @param current column of the database
	 * @return a description for every difference, empty when they are equal
	 */
	public List<String> getDatabaseDifferences(MTable table, DatabaseColumn current) {
		List<String> differences = new ArrayList<>();
		String requiredType = getRequiredType(current);
		if (requiredType != null) {
			differences.add(MSG_DataTypeChanged + " " + current.getTypeDescription() + " -> " + requiredType);
		}
		if (isMandatoryChanged(current)) {
			differences.add(MSG_ManadatoryValueChanged + " " + current.isNotNull() + " -> " + isMandatory());
		}
		if (isDefaultChanged(table, current)) {
			differences.add(MSG_DefaultValueChanged + " " + current.getDefaultValue() + " -> " + getDatabaseDefaultValue());
		}
		return differences;
	}

	/**
	 *  Get SQL Modify command
	 *  @param table table
	 *  @param setNullOption generate null / not null statement
	 *  @return sql separated by ;
	 */
	public String getSQLModify (MTable table, boolean setNullOption)
	{
		return getSQLModify(table, null, setNullOption);
	}
	
	/**
	 *  Get SQL Modify command
	 *  @param table table
	 *  @param oldColumnName the oldColumnName or null if there is no change.
	 *  @param setNullOption generate null / not null statement
	 *  @return sql separated by ;
	 */
	public String getSQLModify (MTable table, String oldColumnName, boolean setNullOption)
	{
		return getSQLModify(table, oldColumnName, setNullOption, null);
	}

	/**
	 *  Get SQL Modify command with only the differences with the database
	 *  @param table table
	 *  @param oldColumnName the oldColumnName or null if there is no change.
	 *  @param setNullOption generate null / not null statement
	 *  @param current column of the database. Null if it is unknown: the data type is not changed and the default is always set
	 *  @return sql separated by ;
	 */
	private String getSQLModify (MTable table, String oldColumnName, boolean setNullOption, DatabaseColumn current)
	{
		StringBuffer sql = new StringBuffer();
		if (oldColumnName != null) {
			// Rename the column in the database
			sql = new StringBuffer("ALTER TABLE ")
					.append(table.getTableName())
					.append(" RENAME COLUMN ").append(oldColumnName).append(" TO ")
					.append(getColumnName())
					.append(DB.SQLSTATEMENT_SEPARATOR);
		}

		//  The data type goes first: the default value has to be valid for the new type
		String requiredType = current == null ? null : getRequiredType(current);
		if (requiredType != null) {
			sql.append(getSQLModifyType(table, current, requiredType)).append(DB.SQLSTATEMENT_SEPARATOR);
		}

		//  The default value of a key column is not managed
		if (isTableKey(table)) {
			if (current != null && setNullOption) {
				sql.append("ALTER TABLE ").append(table.getTableName())
						.append(DB.isOracle() ? " MODIFY " : " ALTER COLUMN ").append(getColumnName())
						.append(DB.isOracle() ? "" : isMandatory() ? " SET" : " DROP")
						.append(DB.isOracle() && !isMandatory() ? " NULL" : " NOT NULL");
			}
			if (sql.length() == 0)
				return null;
			return sql.toString();
		}

		StringBuffer sqlBase = new StringBuffer("ALTER TABLE ");
		if(DB.isOracle() && "CLOB".equals(getSQLDataType())) {

			// ALTER TABLE <TABLE_NAME> ADD <COLUMN_NAME>_T CLOB;
			sqlBase.append(table.getTableName())
					.append(" ADD ").append(getColumnName()).append("_T CLOB")
					.append(DB.SQLSTATEMENT_SEPARATOR);

			// UPDATE <TABLE_NAME> SET <COLUMN_NAME>_T = <COLUMN_NAME>;
			sqlBase.append("UPDATE ").append(table.getTableName()).append(" SET ")
					.append(getColumnName()).append("_T = ")
					.append(getColumnName()).append(DB.SQLSTATEMENT_SEPARATOR);

			// ALTER TABLE <TABLE_NAME> DROP(<COLUMN_NAME>);
			sqlBase.append("ALTER TABLE ").append(table.getTableName()).append(" DROP(")
					.append(getColumnName()).append(")")
					.append(DB.SQLSTATEMENT_SEPARATOR);

			// ALTER TABLE <TABLE_NAME> RENAME COLUMN <COLUMN_NAME>_T TO <COLUMN_NAME>;
			sqlBase.append("ALTER TABLE ").append(table.getTableName()).append(" RENAME COLUMN ")
					.append(getColumnName()).append("_T TO ").append(getColumnName())
					.append(DB.SQLSTATEMENT_SEPARATOR);

			//	Default
			String defaultValue = getDefaultValueSQL();
			sqlBase.append(" ALTER TABLE ")
					.append(table.getTableName())
					.append(" MODIFY ")
					.append(getColumnName())
					.append(" DEFAULT ")
					.append(defaultValue)
					.append(DB.SQLSTATEMENT_SEPARATOR);

			sql.append(sqlBase);
		} else {

			// For non ID columns, we can manage defaults and other stuff
			sqlBase.append(table.getTableName())
					.append(" ALTER COLUMN ").append(getColumnName());
			//	Default
			String defaultValue = getDefaultValueSQL();
			if (current == null || isDefaultChanged(table, current)
					|| (requiredType != null && !defaultValue.equals("NULL"))) {
				sql.append(sqlBase).append(" SET DEFAULT ").append(defaultValue).append(DB.SQLSTATEMENT_SEPARATOR);
			}

			//	Constraint
			//  TODO - rename inline constraints?

			//	Null Values - set to the default everywhere the value is currently null
			if (isMandatory() && (current == null || !current.isNotNull()) && !defaultValue.equals("NULL")) {
				StringBuffer sqlSet = new StringBuffer("UPDATE ")
						.append(table.getTableName())
						.append(" SET ").append(getColumnName())
						.append("=").append(defaultValue)
						.append(" WHERE ").append(getColumnName()).append(" IS NULL");
				sql.append(sqlSet).append(DB.SQLSTATEMENT_SEPARATOR);
			}

			//	Null
			if (setNullOption)  // TODO Fails if there is a constraint on this column.
			{
				//  This may fail if the column has a calculated default and there are currently null values
				//  in the column.  Solution is to set the default to a specific value, sync then reset to
				//  the calculated default or manage the update via the database directly.
				StringBuffer sqlNull = new StringBuffer(sqlBase);
				if (isMandatory())
					sqlNull.append(" SET NOT NULL");
				else
					sqlNull.append(" DROP NOT NULL");
				sql.append(sqlNull);
			}
		}
		//
		return sql.toString();
	}	//	getSQLModify

	/**	Views that use the column, directly or by means of another view: the ones used by others are the last	*/
	private static final String DEPENDENT_VIEWS_SQL = String.join("\n",
			"WITH RECURSIVE dependency AS (",
			"SELECT DISTINCT r.ev_class AS relatedId, d.refobjid AS sourceId, d.refobjsubid AS sourceColumn",
			"FROM pg_depend d INNER JOIN pg_rewrite r ON (r.oid = d.objid)",
			"WHERE d.classid = 'pg_rewrite'::regclass AND d.refclassid = 'pg_class'::regclass AND d.refobjid <> r.ev_class",
			"), related AS (",
			"SELECT d.relatedId, 1 AS level FROM dependency d",
			"INNER JOIN pg_attribute a ON (a.attrelid = d.sourceId AND a.attnum = d.sourceColumn)",
			"WHERE d.sourceId = '@TableName@'::regclass AND a.attname = '@ColumnName@'",
			"UNION",
			"SELECT d.relatedId, r.level + 1 FROM related r INNER JOIN dependency d ON (d.sourceId = r.relatedId)",
			")",
			"SELECT c.oid AS viewId, c.oid::regclass::text AS viewName,",
			"CASE c.relkind WHEN 'm' THEN 'MATERIALIZED VIEW' ELSE 'VIEW' END AS viewType",
			"FROM related r INNER JOIN pg_class c ON (c.oid = r.relatedId)",
			"GROUP BY c.oid, c.relkind ORDER BY MAX(r.level) DESC, c.oid");

	/**	Statements that create a dropped view as it was: definition, indexes, rules, triggers, comments, privileges and owner	*/
	private static final String RESTORE_VIEW_SQL = String.join("\n",
			"SELECT statement FROM (",
			"SELECT 1 AS position, 'CREATE ' || dependent.viewType || ' ' || dependent.viewName",
			"|| COALESCE(' WITH (' || array_to_string(c.reloptions, ', ') || ')', '') || ' AS ' || rtrim(pg_get_viewdef(c.oid), ';')",
			"|| CASE WHEN c.relkind = 'm' AND NOT c.relispopulated THEN ' WITH NO DATA' ELSE '' END AS statement",
			"FROM pg_class c WHERE c.oid = dependent.viewId",
			"UNION ALL SELECT 2, pg_get_indexdef(i.indexrelid) FROM pg_index i WHERE i.indrelid = dependent.viewId",
			"UNION ALL SELECT 3, pg_get_ruledef(r.oid) FROM pg_rewrite r WHERE r.ev_class = dependent.viewId AND r.rulename <> '_RETURN'",
			"UNION ALL SELECT 4, pg_get_triggerdef(t.oid) FROM pg_trigger t WHERE t.tgrelid = dependent.viewId AND NOT t.tgisinternal",
			"UNION ALL SELECT 5, 'COMMENT ON ' || CASE WHEN a.attname IS NULL THEN dependent.viewType || ' ' || dependent.viewName",
			"ELSE 'COLUMN ' || dependent.viewName || '.' || quote_ident(a.attname) END || ' IS ' || quote_literal(m.description)",
			"FROM pg_description m LEFT JOIN pg_attribute a ON (a.attrelid = m.objoid AND a.attnum = m.objsubid AND m.objsubid > 0)",
			"WHERE m.classoid = 'pg_class'::regclass AND m.objoid = dependent.viewId",
			"UNION ALL SELECT 6, 'GRANT ' || p.privilege_type || p.columnName || ' ON ' || dependent.viewName || ' TO '",
			"|| CASE WHEN p.grantee = 0 THEN 'PUBLIC' ELSE quote_ident(pg_get_userbyid(p.grantee)) END",
			"|| CASE WHEN p.is_grantable THEN ' WITH GRANT OPTION' ELSE '' END",
			"FROM (SELECT '' AS columnName, x.* FROM pg_class c CROSS JOIN LATERAL aclexplode(c.relacl) x WHERE c.oid = dependent.viewId",
			"UNION ALL SELECT ' (' || quote_ident(a.attname) || ')', x.* FROM pg_attribute a CROSS JOIN LATERAL aclexplode(a.attacl) x",
			"WHERE a.attrelid = dependent.viewId) p",
			"UNION ALL SELECT 7, 'ALTER ' || dependent.viewType || ' ' || dependent.viewName || ' OWNER TO ' || quote_ident(pg_get_userbyid(c.relowner))",
			"FROM pg_class c WHERE c.oid = dependent.viewId AND pg_get_userbyid(c.relowner) <> current_user",
			") statements ORDER BY position");

	/**
	 * Get the statement that changes the data type (and size) of the column. In PostgreSQL the type of a column used by a
	 * view can not be changed: the dependent views are dropped and created again in the same statement, so all is applied
	 * or nothing changes. A value that does not fit in the new type is an error, it is never cut nor rounded.
	 * @param table
	 * @param current column of the database
	 * @param requiredType new type, in Oracle notation
	 * @return only one statement
	 */
	private String getSQLModifyType(MTable table, DatabaseColumn current, String requiredType)
	{
		String tableName = table.getTableName();
		String columnName = getColumnName();
		if (DB.isOracle()) {
			return "ALTER TABLE " + tableName + " MODIFY " + columnName + " " + requiredType;
		}
		//	The statements inside the block end with a new line: "; " is the separator of the statements of the synchronization
		String end = ";\n";
		String alterColumn = "ALTER TABLE " + tableName + " ALTER COLUMN " + columnName;
		boolean isNumber = requiredType.startsWith("NUMBER");
		String source = current.isCharacter() ? "NULLIF(TRIM(" + columnName + "), '')" : columnName;
		StringBuilder sql = new StringBuilder("DO $sync$\nDECLARE dependent RECORD").append(end)
			.append("restoreStatements TEXT[] := ARRAY[]::TEXT[]").append(end)
			.append("restoreStatement TEXT").append(end)
			.append("BEGIN\n");
		if (isNumber && requiredType.contains("(") && !current.isInteger()) {
			String number = source + "::NUMBER";
			sql.append("IF EXISTS (SELECT 1 FROM ").append(tableName).append(" WHERE ").append(number).append(" <> TRUNC(").append(number).append(")) THEN\n")
				.append("RAISE EXCEPTION 'The column has values with decimals'").append(end)
				.append("END IF").append(end);
		}
		sql.append("FOR dependent IN (").append(DEPENDENT_VIEWS_SQL.replace("@TableName@", tableName.toLowerCase()).replace("@ColumnName@", columnName.toLowerCase())).append(") LOOP\n")
			//	The last dropped is the first created
			.append("restoreStatements := ARRAY(").append(RESTORE_VIEW_SQL).append(") || restoreStatements").append(end)
			.append("EXECUTE 'DROP ' || dependent.viewType || ' ' || dependent.viewName").append(end)
			.append("END LOOP").append(end);
		//	The default value may not be convertible to the new type
		if (current.getDefaultValue() != null) {
			sql.append(alterColumn).append(" DROP DEFAULT").append(end);
		}
		sql.append(alterColumn).append(" TYPE ").append(requiredType);
		if (current.isCharacter() && (isNumber || requiredType.startsWith("DATE"))) {
			sql.append(" USING ").append(source).append("::").append(requiredType);
		}
		sql.append(end);
		//	Keep the default value of the database when the dictionary does not define it
		if (current.hasDefaultValue() && (getDatabaseDefaultValue() == null || isTableKey(table))) {
			sql.append(alterColumn).append(" SET DEFAULT ").append(current.getDefaultExpression()).append(end);
		}
		sql.append("FOREACH restoreStatement IN ARRAY restoreStatements LOOP\n")
			.append("EXECUTE restoreStatement").append(end)
			.append("END LOOP").append(end)
			.append("END $sync$");
		return sql.toString();
	}	//	getSQLModifyType

	/**
	 * 	Get SQL Data Type
	 *	@return e.g. NVARCHAR2(60)
	 */
	public String getSQLDataType()
	{
		String columnName = getColumnName();
		int dt = getAD_Reference_ID();
		return DisplayType.getSQLDataType (dt, columnName, getFieldLength(), getAD_Reference_Value_ID());
	}	//	getSQLDataType
	
	/**
	 * 	Get Table Constraint
	 *	@param tableName table name
	 *	@return table constraint
	 */
	public String getConstraint(String tableName)
	{
		if (isKey()) {
			String constraintName;
			if (tableName.length() > 26)
			// Oracle restricts object names to 30 characters
			constraintName = tableName.substring(0, 26) + "_Key";
			else
				constraintName = tableName + "_Key";
			return "CONSTRAINT " + constraintName + " PRIMARY KEY (" + getColumnName() + ")";
		}
		/**
		if (getAD_Reference_ID() == DisplayType.TableDir 
			|| getAD_Reference_ID() == DisplayType.Search)
			return "CONSTRAINT " ADTable_ADTableTrl
				+ " FOREIGN KEY (" + getColumnName() + ") REFERENCES "
				+ AD_Table(AD_Table_ID) ON DELETE CASCADE
		**/
		
		return "";
	}	//	getConstraint
	
	/**
	 * 	String Representation
	 *	@return info
	 */
	public String toString()
	{
		StringBuffer sb = new StringBuffer ("MColumn[");
		sb.append (get_ID()).append ("-").append (getColumnName()).append ("]");
		return sb.toString ();
	}	//	toString

	/**
	 * Get Column ID
	 * @param tableName
	 * @param columnName
     * @return
     */
	public static int getColumn_ID(String tableName,String columnName) {
		int m_table_id = MTable.getTable_ID(tableName);
		if (m_table_id == 0)
			return 0;
			
		int retValue = 0;
		String SQL = "SELECT AD_Column_ID FROM AD_Column WHERE AD_Table_ID = ?  AND columnname = ?";
		try
		{
			PreparedStatement pstmt = DB.prepareStatement(SQL, null);
			pstmt.setInt(1, m_table_id);
			pstmt.setString(2, columnName);
			ResultSet rs = pstmt.executeQuery();
			if (rs.next())
				retValue = rs.getInt(1);
			rs.close();
			pstmt.close();
		}
		catch (SQLException e)
		{
			s_log.log(Level.SEVERE, SQL, e);
			retValue = -1;
		}
		return retValue;
	}
	//end vpj-cd e-evolution
	
	/**
	* Get Table Id for a column
	* @param ctx context
	* @param AD_Column_ID id
	* @param trxName transaction
	* @return MColumn
	*/
	public static int getTable_ID(Properties ctx, int AD_Column_ID, String trxName)
	{
		String sqlStmt = "SELECT AD_Table_ID FROM AD_Column WHERE AD_Column_ID=?";
		return DB.getSQLValue(trxName, sqlStmt, AD_Column_ID);
	}

	/**
	 * Sync this column with the database
	 * @return Error Message or SQL used to make the change
	 */
	public String syncDatabase()
	{
		return syncDatabase(null);
	}
	
	public String syncDatabase(Connection conn) {
		return syncDatabase(conn, false);
	}
	
	public String syncDatabase(Connection conn, boolean isOnlyReport) {
	
		s_log.config("");
				
		//  Flag if we should close the connection.
		boolean closeConn = false;
		
		boolean errorOccured = true;
		//	The column was synchronized but could not be made mandatory: the flag stays to show it is still pending
		boolean isNotNullPending = false;
		//	The column did not exist and appeared before it was added
		boolean isAlreadyAdded = false;

		String returnMessage = "";

		// Shouldn't happen - see beforeSave - but in case
		if (this.isVirtualColumn())
		{
			markSyncComplete();
			return MSG_CannotSyncVirtualColumn;  
		} 
		
		// The table has to be in the cache or a new table will be created
		// so load it explicitly from the cache and not with new MTable ...
		MTable table = MTable.get(getCtx(), getAD_Table_ID());
		if (table.get_ID() == 0)
			throw new AdempiereException("@NotFound@ @AD_Table_ID@ " + getAD_Table_ID());
		
		// Shouldn't happen - see beforeSave
		if (table.isView())
		{
			markSyncComplete();
			return MSG_CannotSyncView; 
		}
				
		table.set_TrxName(get_TrxName());  // otherwise table.getSQLCreate may miss current column
		
		//	Find Column in Database
		ResultSet rs= null;
		try {

			if (this.getAD_Table_ID() == MColumn.Table_ID
				|| this.getAD_Table_ID() == MTable.Table_ID)
			{
				conn = DB.getConnectionRO();
				closeConn = true;
			}
			else if (conn == null)
			{
				if (get_TrxName() != null && !get_TrxName().isEmpty())
				{
					conn = Trx.get(get_TrxName(), true).getConnection();
					//  Will be closed when the transaction is closed.
				}
				else
				{
					conn = DB.getConnectionRO();
					closeConn = true;
				}
			}
			
			//  Sync the table
			returnMessage = table.syncDatabase(conn, isOnlyReport);
			if (MColumn.MSG_NoSQLNOChangesMade.equals(returnMessage))
				returnMessage = "";
			else
				returnMessage = table.getTableName() + ": " + returnMessage + "<br>";
			
			// Reload in case the table sync changed something.
			this.load(get_TrxName());

			//  Get the old column name. This could have been set
			//  some time ago.
			String oldColumnName = getNameOldValue();

			if (oldColumnName != null && oldColumnName.equalsIgnoreCase(getColumnName())){ // There is no name change
				oldColumnName = null;
			}

			//  The query of database metadata will not see tables or columns changed/added in 
			//  the current transaction. For table name changes, the change in primary 
			//  key column name is done within the MTable model.
			DatabaseMetaData md = conn.getMetaData();
			String catalog = DB.getDatabase().getCatalog();
			String schema = DB.getDatabase().getSchema();
			String tableName = table.getTableName();
			if (md.storesUpperCaseIdentifiers())
			{
				tableName = tableName.toUpperCase();
			}
			else if (md.storesLowerCaseIdentifiers())
			{
				tableName = tableName.toLowerCase();
			}
			String sql = null;
			Boolean oldColumnExists = false;
			Boolean currentColumnExists = false;
			DatabaseColumn currentColumn = null;
			//
			//  Find the table.  Tables can be new with no columns assigned.
			//  This is a problem if the table name changed in this transaction - 
			//  the table will not be found and a new table will be created.
			isNewTable = true;
			rs = md.getTables(catalog, schema, tableName, null);
			while (rs.next())
			{
				//	The name is a pattern (the underscore is any character)
				if (tableName.equalsIgnoreCase(rs.getString("TABLE_NAME")))
					isNewTable = false;
			}
			rs.close();
			rs = null;
			
			//  The table should have been sync'd already so isNewTable should
			//  be false.  In case, test and create it.
			if (isNewTable) {
				sql = table.getSQLCreate ();
			}
			else {
				Map<String, DatabaseColumn> databaseColumns = DatabaseColumn.getColumns(conn, table.getTableName());
				oldColumnExists = oldColumnName != null && databaseColumns.containsKey(oldColumnName.toLowerCase());
				//	With a name change the current definition is the one of the old column
				currentColumn = databaseColumns.get(getColumnName().toLowerCase());
				currentColumnExists = currentColumn != null;
				if (currentColumn == null && oldColumnExists) {
					currentColumn = databaseColumns.get(oldColumnName.toLowerCase());
				}

				// Check if the column is part of the primary key of the table
				if (currentColumn != null && currentColumn.isPrimaryKey() && !isKey() && !isParent())
				{
					returnMessage += MSG_ColumnPartOfKeyButNotKeyOrParentInAD + "<br>";
				}

				//	No existing column
				if (!oldColumnExists && !currentColumnExists) {
					returnMessage += MSG_ColumnDoesNotExistAndWillBeAdded + "<br>";
					sql = getSQLAdd(table);
				}
				// Name change or no name change
				else if (oldColumnExists && !currentColumnExists || !oldColumnExists && currentColumnExists) {
					//  Update the current column
					//  Check if we really need to do this.
					//  Note that the mandatory column implies the database column
					//  should be not null. The default value can be null, if using
					//  a calculated value for example.  There may be errors if 
					//  changing a non mandatory column to mandatory if the table
					//  already has rows with null values in this column.  In this
					//  case, the null values can be set to a non null value by setting
					//  the default logic to a static value before syncing the column.
					//  Then change the default logic to the calculated equation and 
					//  sync again.
					boolean isRenamed = oldColumnExists;
					//	The old name can belong to another column of the same table in the dictionary (e.g. an old
					//	NameOldValue that was never synchronized): that database column is not renamed, because its data
					//	is not this column's
					if (isRenamed && isColumnNameUsedByOtherColumn(oldColumnName)) {
						String message = tableName + "." + getColumnName() + ": not renamed from " + oldColumnName
								+ ", that name belongs to another column of the table in the dictionary";
						log.warning(message);
						throw new AdempiereException(message);
					}
					if (isRenamed) {
						returnMessage += MSG_ColumnNameChanged + " " + oldColumnName + " -> " + getColumnName() + "<br>";
					}
					List<String> differences = getDatabaseDifferences(table, currentColumn);
					for (String difference : differences) {
						returnMessage += difference + "<br>";
					}
					if (isRenamed || !differences.isEmpty()) {
						log.info(tableName + "." + getColumnName() + ": " + differences);
						sql = getSQLModify(table, isRenamed ? oldColumnName : null, isMandatoryChanged(currentColumn), currentColumn);
						if (Util.isEmpty(sql, true)) {
							sql = null;
						}
					}
				}
				// Both exist - which is a problem - so throw an error
				else if (oldColumnExists && currentColumnExists) {
					throw new AdempiereException(Msg.translate(getCtx(), MSG_SyncErrorColumnAlreadyExists) + " " + oldColumnName + "->" + getColumnName());
				}
			}			
			
			String trxName = get_TrxName();
			
			if ( sql != null )
			{
				returnMessage += "SQL: " + sql;

				if (!isOnlyReport)
				{
					//	The statements that make the column mandatory (SET NOT NULL) are applied apart: they fail when
					//	the table already has rows without a value, and that must not undo the rest of the synchronization
					List<String> hardStatements = new ArrayList<>();
					List<String> notNullStatements = new ArrayList<>();
					for (String statement : DatabaseColumn.splitStatements(sql)) {
						if (Util.isEmpty(statement, true)) {
							continue;
						}
						if (statement.trim().toUpperCase().matches("(?s).*\\sSET\\s+NOT\\s+NULL$")) {
							notNullStatements.add(statement);
						} else {
							hardStatements.add(statement);
						}
					}
					try {
						log.info("Syncing column " + this.getColumnName() + ": " + sql);
						log.info("Transaction: " + trxName + ", get_TrxName(): " + get_TrxName());
						if (hardStatements.isEmpty()) {
							errorOccured = false;
						} else if (Util.isEmpty(trxName, true)) {
							//	Without transaction every statement would be confirmed on its own: use one so all are applied or none
							Trx.run(localTrxName -> hardStatements.forEach(statement -> DB.executeUpdateEx(statement, localTrxName)));
							errorOccured = false;
						} else {
							//	A failed statement is undone, so the transaction can still be used
							Trx trx = Trx.get(trxName, true);
							Savepoint savepoint = trx.setSavepoint(null);
							try {
								hardStatements.forEach(statement -> DB.executeUpdateEx(statement, trxName));
								trx.commit(true);
							} catch (Exception e) {
								rollback(trx, savepoint);
								throw e;
							}
							errorOccured = false;
						}
						if (!errorOccured) {
							returnMessage += "<br>" + MSG_SQLSuccessfullyApplied;
							//	Mandatory: a failure is reported, the column stays as it is and the next ones continue
							for (String notNullStatement : notNullStatements) {
								try {
									if (Util.isEmpty(trxName, true)) {
										Trx.run(localTrxName -> DB.executeUpdateEx(notNullStatement, localTrxName));
									} else {
										Trx trx = Trx.get(trxName, false);
										Savepoint savepoint = trx.setSavepoint(null);
										try {
											DB.executeUpdateEx(notNullStatement, trxName);
											//	Release the lock of the table: another connection may need to read it (AD_Table, AD_Column)
											trx.commit(true);
										} catch (Exception e) {
											rollback(trx, savepoint);
											throw e;
										}
									}
								} catch (Exception e) {
									isNotNullPending = true;
									String message = tableName + "." + getColumnName() + ": NOT NULL not applied: " + e.getLocalizedMessage();
									log.warning(message);
									returnMessage += "<br>" + "@Error@ " + message;
								}
							}
						}
					}
					catch (Exception e) 
					{
					
						log.severe("Manual intervention required: Cannot sync column: " + getColumnName());
						returnMessage +=  "<br>" + "@Error@: " + MSG_ErrorSyncingColumn + " " + tableName + "." + getColumnName(); 
						returnMessage += "<br>" + e.getLocalizedMessage();
						//	Created meanwhile by another transaction
						isAlreadyAdded = !currentColumnExists && !oldColumnExists
								&& DatabaseColumn.getColumns(conn, table.getTableName()).containsKey(getColumnName().toLowerCase());
					}
					
					if (getAD_Table_ID() == I_AD_Column.Table_ID || getAD_Table_ID() == I_AD_Table.Table_ID)
					{
						//  #2428 - Need to explicitly identify the columns in AD_Table and AD_Column
						s_log.config("There has been a change in the AD_Table or AD_Column structure.  Resetting the columns in POInfo");
						POInfo.resetPOInfoColumnList();
					}
				
					// Remove the old table definition from cache 
					POInfo.removeFromCache(getAD_Table_ID());
					
				}
				//	Throw message
				//	In report mode nothing is executed, so the message (the SQL) is the result, not an error
				if (isAlreadyAdded) {
					returnMessage += MSG_ColumnAlreadyExists;
				} else if(!isOnlyReport && errorOccured) {
					throw new DBException(returnMessage);
				}
			}
			else
			{
				returnMessage += MSG_NoSQLNOChangesMade; 
				//	The database already has the definition of the dictionary: nothing is pending
				errorOccured = false;
			}
		} 
		catch (SQLException|DBException e ) {
			throw new AdempiereException(e);
		}
		finally {
			DB.close(rs);
			if (closeConn && conn != null) {
				try {
					conn.close();
				} catch (Exception e) {}
				conn = null;
			}
		}

		//  Success.  Remove the sync flags from this record
		if (!isOnlyReport && !errorOccured && !isNotNullPending)
			markSyncComplete();

		return returnMessage;

	}

	/**
	 * Verify if another column of the same table in the dictionary has this column name
	 * @param columnName column name
	 * @return true when another column uses the name (case insensitive)
	 */
	private boolean isColumnNameUsedByOtherColumn(String columnName) {
		int otherColumnId = DB.getSQLValueEx(get_TrxName(),
				"SELECT MAX(AD_Column_ID) FROM AD_Column WHERE AD_Table_ID=? AND UPPER(ColumnName)=UPPER(?) AND AD_Column_ID<>?",
				getAD_Table_ID(), columnName, getAD_Column_ID());
		return otherColumnId > 0;
	}	//	isColumnNameUsedByOtherColumn

	/**
	 * Undo until the savepoint, or everything when the savepoint is not valid anymore
	 */
	private static void rollback(Trx trx, Savepoint savepoint) {
		try {
			trx.rollback(savepoint);
		} catch (SQLException e) {
			trx.rollback();
		}
	}

	/**
	 * Verify if a columnName is suggested for selection column
	 * @param columnName
	 * @param caseSensitive
	 * @return
	 */
	public static boolean isSuggestSelectionColumn(String columnName, boolean caseSensitive) {
		if (Util.isEmpty(columnName, true))
			return false;
		//
        if (columnName.equals("Value") || (!caseSensitive && columnName.equalsIgnoreCase("Value")))
            return true;
        else if (columnName.equals("Name") || (!caseSensitive && columnName.equalsIgnoreCase("Name")))
            return true;
        else if (columnName.equals("DocumentNo") || (!caseSensitive && columnName.equalsIgnoreCase("DocumentNo")))
            return true;
        else if (columnName.equals("Description") || (!caseSensitive && columnName.equalsIgnoreCase("Description")))
            return true;
        else if (columnName.indexOf("Name") != -1
        		|| (!caseSensitive && columnName.toUpperCase().indexOf("Name".toUpperCase()) != -1) )
            return true;
        else
        	return false;
	}
	
	/**
	 * Verify if the value changed required a synchronizing on DB
	 * @param columnName
	 * @return
	 */
	public static boolean isForSynchronizeColumn(String columnName) {
		if (Util.isEmpty(columnName, true))
			return false;
		//	Verify
		return columnName.equals(I_AD_Column.COLUMNNAME_IsMandatory)
				|| columnName.equals(I_AD_Column.COLUMNNAME_IsParent)
				|| columnName.equals(I_AD_Column.COLUMNNAME_ColumnName)
				|| columnName.equals(I_AD_Column.COLUMNNAME_AD_Reference_ID)
				|| columnName.equals(I_AD_Column.COLUMNNAME_FieldLength)
				|| columnName.equals(I_AD_Column.COLUMNNAME_IsKey)
				|| columnName.equals(I_AD_Column.COLUMNNAME_DefaultValue);
	}
	
	/**
	 * Verify if column name and display type allow copy
	 * @param ctx
	 * @param p_AD_Column_ID
	 * @return
	 */
	public static boolean isAllowCopy(Properties ctx, int p_AD_Column_ID) {
		MColumn column = MColumn.get(ctx, p_AD_Column_ID);
		//	Set values from column
		if(column != null) {
			//	for Allow copy
			isAllowCopy(column.getColumnName(), column.getAD_Reference_ID());
			//	
			return true;
		}
		//	Default return
		return false;
	}
	
	/**
	 * Verify if is allow copy of column
	 * @param columnName
	 * @param referenceId
	 * @return
	 */
	public static boolean isAllowCopy(String columnName, int referenceId) {
		if(DisplayType.ID == referenceId
				|| DisplayType.Location == referenceId
				|| M_Element.isReservedColumnName(columnName)) {
			return false;
		}
		//	Default
		return true;
	}

	/**
	 * Determine the minimum allowable value for the KeyColumn.  Columns that end
	 * in "_ID" typically can have values of null or > 0.  In a few tables, the value
	 * "0" is valid.
	 * @param columnName
	 * @return
	 */
	public static Integer getKeyColumnFirstValue(String columnName) {

		Integer firstOK = null;
		
		if (columnName.endsWith("_ID"))
		{
			//	check special column  TODO hard-coded. Add to AD_Column to make this configurable
			if (columnName.equals("AD_Client_ID") || columnName.equals("AD_Org_ID")
				|| columnName.equals("Record_ID") || columnName.equals("C_DocType_ID")
				|| columnName.equals("Node_ID") || columnName.equals("AD_Role_ID")
				|| columnName.equals("M_AttributeSet_ID") || columnName.equals("M_AttributeSetInstance_ID")
// Coming soon	|| columnName.equals("M_MPolicyTicket_ID")
				|| columnName.equals("M_Warehouse_ID")) {
				firstOK = Integer.valueOf(0);
			}
			else
				firstOK = Integer.valueOf(1);
		}
		return firstOK;
	}
	
	/**
	 * Check if the column changes/additions should be sync'd automatically or by the 
	 * {@link org.compiere.process.ColumnSync} process. New tables are added along
	 * with the columns.  Table name changes are always synchronized automatically.
	 * <p>The auto sync can be configured by setting a system configurator for 
	 * {@link #SYSCONFIG_DATABASE_AUTO_SYNC} to something other the 'N', the default.
	 * @return true if the sync is automatic.
	 */
	public static boolean isAutoSync() {
		return !"N".equals(MSysConfig.getValue(SYSCONFIG_DATABASE_AUTO_SYNC,"N",Env.getAD_Client_ID(Env.getCtx())));
	}

	/**
	 * Set the flags for isSyncRequired and NameOldValue when the sync is complete 
	 * or not required. 
	 */
	public void markSyncComplete() {
		if (isRequiresSync() || getNameOldValue() != null)
		{
			setIsDirectLoad(true);
			set_ValueNoCheck(COLUMNNAME_RequiresSync, Boolean.valueOf(false));
			set_ValueNoCheck(COLUMNNAME_NameOldValue, null);
			saveEx();
		}			
	}

	
}	//	MColumn
