package com.niccholaspage.Fe.Databases;

import com.niccholaspage.Fe.API.Account;
import com.niccholaspage.Fe.Fe;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public abstract class DatabaseSQL extends DatabaseGeneric
{
	private final boolean supportsModification;
	private final long pingDelay         = 20 * 60;
	protected String tableAccounts       = "fe_accounts";
	protected String tableVersion        = "fe_version";
	protected String columnAccountsUser  = "name";
	protected String columnAccountsUUID  = "uuid";
	protected String columnAccountsMoney = "money";
	// volatile: der Ping-Task ersetzt die Connection aus einem anderen Thread.
	protected volatile Connection connection;
	protected abstract Connection getNewConnection();
	protected abstract PreparedStatement getSaveStatement(Account account) throws SQLException;

	/** Loggt einen SQL-Fehler mit Kontext (welche Operation fehlgeschlagen ist). */
	protected void logSQLError(String context, SQLException ex)
	{
		plugin.getLogger().log(java.util.logging.Level.SEVERE, "SQL error while " + context + ": " + ex.getMessage(), ex);
	}

	/** Schema-Fehler, die bedeuten, dass das Ziel schon existiert - also kein echter Fehler. */
	private static boolean isBenignSchemaError(SQLException ex)
	{
		final String message = ex.getMessage();
		if(message == null)
			return false;
		final String lower = message.toLowerCase();
		return lower.contains("already exists") || lower.contains("duplicate column name");
	}

	public DatabaseSQL(Fe plugin, boolean supportsModification)
	{
		super(plugin);
		this.supportsModification = supportsModification;
		plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, new Runnable()
		{
			@Override
			public void run()
			{
				synchronized(DatabaseSQL.this)
				{
					try
					{
						if(connection != null && !connection.isClosed())
							connection.createStatement().execute("/* ping */ SELECT 1;");
					} catch(SQLException e) {
						connection = getNewConnection();
					}
				}
			}
		}, pingDelay, pingDelay);
	}
	@Override
	public boolean initialize()
	{
		return checkConnection();
	}
	@Override
	public synchronized void close()
	{
		try
		{
			if(connection != null)
				connection.close();
		} catch(SQLException ex) {
			logSQLError("closing the connection", ex);
		}
	}
	@Override
	public synchronized List<Account> loadAccounts()
	{
		checkConnection();
		try(ResultSet set = connection.createStatement().executeQuery("SELECT * FROM `" + tableAccounts + "`;"))
		{
			while(set.next())
				fromResultSet(set);
		} catch(SQLException ex) {
			logSQLError("loading accounts", ex);
		}
		return new ArrayList<>(accounts.values());
	}
	private Account fromResultSet(ResultSet set) throws SQLException
	{
		final String name = set.getString(columnAccountsUser);
		final String uuid = set.getString(columnAccountsUUID);
		final AccountInt account = new AccountInt(plugin, this,
			name, uuid != null ? UUID.fromString(uuid) : null,
			set.getDouble(columnAccountsMoney));
		if(name != null && !"".equals(name))
			accounts.put(name, account);
		if(uuid != null && !"".equals(uuid))
			accounts.put(uuid, account);
		return account;
	}
	@Override
	public synchronized void saveAccount(Account account)
	{
		checkConnection();
		try
		{
			// Erst UPDATE auf die existierende Zeile. Die SQLite-Tabelle hat
			// keinen Unique-Index - ein blindes INSERT (auch OR REPLACE)
			// haette immer neue Zeilen angehaeuft, und reloadAccount haette
			// spaeter wieder den aeltesten Stand gelesen.
			if(updateAccountRow(account) > 0)
				return;
			try(PreparedStatement ps = getSaveStatement(account))
			{
				ps.executeUpdate();
			}
		} catch(SQLException ex) {
			logSQLError("saving account " + describeAccount(account), ex);
		}
	}
	/** Aktualisiert eine existierende Zeile; liefert die Anzahl betroffener Zeilen. */
	private int updateAccountRow(Account account) throws SQLException
	{
		final UUID uuid = account.getUUID();
		if(uuid != null)
		{
			// name nur mitschreiben, wenn vorhanden (NOT-NULL-Bedingung)
			final String sql = account.getName() != null
				? "UPDATE `" + tableAccounts + "` SET `" + columnAccountsUser + "` = ?, `" + columnAccountsMoney + "` = ? WHERE `" + columnAccountsUUID + "` = ?;"
				: "UPDATE `" + tableAccounts + "` SET `" + columnAccountsMoney + "` = ? WHERE `" + columnAccountsUUID + "` = ?;";
			try(PreparedStatement ps = connection.prepareStatement(sql))
			{
				if(account.getName() != null)
				{
					ps.setString(1, account.getName());
					ps.setDouble(2, account.getMoney());
					ps.setString(3, uuid.toString());
				} else {
					ps.setDouble(1, account.getMoney());
					ps.setString(2, uuid.toString());
				}
				if(ps.executeUpdate() > 0)
					return 1;
			}
			// Zeile existiert evtl. nur unter dem Namen (alte Datenbank ohne
			// UUIDs): die UUID nachtragen, statt eine zweite Zeile anzulegen.
			if(account.getName() != null && !"".equals(account.getName()))
			{
				try(PreparedStatement ps = connection.prepareStatement(
					"UPDATE `" + tableAccounts + "` SET `" + columnAccountsUUID + "` = ?, `" + columnAccountsMoney + "` = ? WHERE `" + columnAccountsUser + "` = ? AND `" + columnAccountsUUID + "` IS NULL;"))
				{
					ps.setString(1, uuid.toString());
					ps.setDouble(2, account.getMoney());
					ps.setString(3, account.getName());
					if(ps.executeUpdate() > 0)
						return 1;
				}
			}
			return 0;
		}
		try(PreparedStatement ps = connection.prepareStatement(
			"UPDATE `" + tableAccounts + "` SET `" + columnAccountsMoney + "` = ? WHERE `" + columnAccountsUser + "` = ?;"))
		{
			ps.setDouble(1, account.getMoney());
			ps.setString(2, account.getName());
			return ps.executeUpdate();
		}
	}
	@Override
	public synchronized void reloadAccount(Account account)
	{
		checkConnection();
		final UUID uuid = account.getUUID();
		// Bei SQLite (kein Unique-Index, historische Duplikate moeglich) den
		// neuesten Datensatz lesen, nicht den aeltesten.
		final String query = (uuid != null
			? "SELECT * FROM `" + tableAccounts + "` WHERE `" + columnAccountsUUID + "` = ?"
			: "SELECT * FROM `" + tableAccounts + "` WHERE `" + columnAccountsUser + "` = ?")
			+ (supportsModification ? ";" : " ORDER BY `rowid` DESC LIMIT 1;");
		try(PreparedStatement ps = connection.prepareStatement(query))
		{
			if(uuid != null)
				ps.setString(1, uuid.toString());
			else
				ps.setString(1, account.getName());
			try(ResultSet set = ps.executeQuery())
			{
				if(set.next())
				{
					final AccountInt internal = (AccountInt)account;
					final String dbuuid = set.getString(columnAccountsUUID);
					final String dbname = set.getString(columnAccountsUser);
					internal.uuid  = dbuuid != null ? UUID.fromString(dbuuid) : internal.uuid;
					internal.name  = dbname != null ? dbname : internal.name;
					internal.money = set.getDouble(columnAccountsMoney);
					if(internal.name != null && !"".equals(internal.name))
						accounts.put(internal.name, account);
					if(internal.uuid != null)
						accounts.put(internal.uuid.toString(), account);
				}
			}
		} catch(SQLException ex) {
			logSQLError("reloading account " + describeAccount(account), ex);
		}
	}
	@Override
	public synchronized void removeAccount(Account account)
	{
		super.removeAccount(account);
		checkConnection();
		final UUID uuid = account.getUUID();
		final String query = uuid != null
			? "DELETE FROM `" + tableAccounts + "` WHERE `" + columnAccountsUUID + "` = ?;"
			: "DELETE FROM `" + tableAccounts + "` WHERE `" + columnAccountsUser + "` = ?;";
		try(PreparedStatement ps = connection.prepareStatement(query))
		{
			if(uuid != null)
				ps.setString(1, uuid.toString());
			else
				ps.setString(1, account.getName());
			ps.executeUpdate();
		} catch(SQLException ex) {
			logSQLError("removing account " + describeAccount(account), ex);
		}
	}
	@Override
	public synchronized void cleanAccountsWithDefaultHoldings()
	{
		checkConnection();
		final double defaultHoldings = plugin.api.getDefaultHoldings();
		final String query = "DELETE FROM `" + tableAccounts + "` WHERE `" + columnAccountsMoney + "` = ?;";
		try(PreparedStatement ps = connection.prepareStatement(query))
		{
			ps.setDouble(1, defaultHoldings);
			ps.executeUpdate();
		} catch(SQLException ex) {
			logSQLError("cleaning accounts with default holdings", ex);
			return;
		}
		// Auch den In-Memory-Cache leeren, sonst schreibt ein folgendes
		// saveAccount() die gerade gelöschten Zeilen wieder zurück.
		purgeCachedAccountsWithMoney(defaultHoldings);
	}
	@Override
	public synchronized void removeAllAccounts()
	{
		checkConnection();
		try
		{
			query("DELETE FROM `" + tableAccounts + "`;");
			accounts.clear();
		} catch(SQLException ex) {
			logSQLError("removing all accounts", ex);
		}
	}

	/** Entfernt alle gecachten Accounts mit dem gegebenen Guthaben aus dem Cache. */
	protected void purgeCachedAccountsWithMoney(double money)
	{
		accounts.values().removeIf(account -> Double.compare(account.getMoney(), money) == 0);
	}

	private String describeAccount(Account account)
	{
		final String name = account.getName();
		return name != null ? "'" + name + "'" : (account.getUUID() != null ? account.getUUID().toString() : "<unknown>");
	}

	protected void setAccountTable(String accountsName)
	{
		this.tableAccounts = accountsName;
	}
	protected void setVersionTable(String versionName)
	{
		this.tableVersion = versionName;
	}
	protected void setAccountsColumnUser(String accountsColumnUser)
	{
		this.columnAccountsUser = accountsColumnUser;
	}
	protected void setAccountsColumnUUID(String accountsColumnUUID)
	{
		this.columnAccountsUUID = accountsColumnUUID;
	}
	protected void setAccountsColumnMoney(String accountsColumnMoney)
	{
		this.columnAccountsMoney = accountsColumnMoney;
	}
	private synchronized boolean checkConnection()
	{
		try
		{
			if(connection == null || connection.isClosed())
			{
				connection = getNewConnection();
				if(connection == null || connection.isClosed())
					return false;
				boolean newDatabase;
				try(ResultSet set = connection.prepareStatement(supportsModification
					? "SHOW TABLES LIKE '" + tableAccounts + "';"
					: "SELECT `name` FROM `sqlite_master` WHERE `type` = 'table' AND `name` = '" + tableAccounts + "';")
					.executeQuery())
				{
					newDatabase = set.next();
				}
				query("CREATE TABLE IF NOT EXISTS `" + tableAccounts + "` (`" + columnAccountsUser + "` VARCHAR(16) NOT NULL, `" + columnAccountsUUID + "` CHAR(36), `" + columnAccountsMoney + "` DOUBLE NOT NULL);");
				query("CREATE TABLE IF NOT EXISTS `" + tableVersion  + "` (`version` INT NOT NULL);");
				if(!supportsModification)
				{
					// Historische Duplikate aufraeumen: durch INSERT OR REPLACE
					// ohne Unique-Index war pro Spieler mehrere Zeilen entstanden.
					// Behalte die neueste Zeile (hoechste rowid) pro Spieler.
					query("DELETE FROM `" + tableAccounts + "` WHERE `rowid` NOT IN ("
						+ "SELECT MAX(`rowid`) FROM `" + tableAccounts + "`"
						+ " GROUP BY COALESCE(NULLIF(`" + columnAccountsUUID + "`, ''), `" + columnAccountsUser + "`));");
				}
				if(supportsModification)
				{
					// Add `id` column
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD COLUMN `id` INT UNSIGNED NOT NULL AUTO_INCREMENT FIRST, ADD PRIMARY KEY (`id`), ADD UNIQUE INDEX `id_UNIQUE` (`id` ASC);");
					} catch(SQLException ex) {
						if(!isBenignSchemaError(ex))
							logSQLError("schema check/migration", ex);
					}
					// Add UNIQUE KEY for UUID
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD UNIQUE INDEX `uuid_UNIQUE` (`" + columnAccountsUUID + "` ASC);");
					} catch(SQLException ex) {
						if(!isBenignSchemaError(ex))
							logSQLError("schema check/migration", ex);
					}
					// Add UNIQUE KEY for nickname
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD UNIQUE INDEX `name_UNIQUE` (`" + columnAccountsUser + "` ASC);");
					} catch(SQLException ex) {
						if(!isBenignSchemaError(ex))
							logSQLError("schema check/migration", ex);
					}
				}
				if(newDatabase)
				{
					int version = getVersion();
					if(version == 0)
					{
						if(supportsModification)
						{
							query("ALTER TABLE `" + tableAccounts + "` MODIFY `" + columnAccountsUser  + "` VARCHAR(16) NOT NULL");
							query("ALTER TABLE `" + tableAccounts + "` MODIFY `" + columnAccountsMoney + "` DOUBLE NOT NULL");
						}
						try
						{
							query("ALTER TABLE `" + tableAccounts + "` ADD `" + columnAccountsUUID + "` CHAR(36);");
						} catch(SQLException ex) {
							// "duplicate column name": alte Datenbanken haben die
							// Spalte schon, nur der Versionseintrag fehlte - unkritisch.
							if(!isBenignSchemaError(ex))
								logSQLError("schema check/migration", ex);
						}
						setVersion(1);
					}
				} else
					setVersion(1);
			}
		} catch(SQLException ex) {
			logSQLError("schema check/migration", ex);
			return false;
		}
		return true;
	}
	private synchronized boolean query(String sql) throws SQLException
	{
		return connection.createStatement().execute(sql);
	}
	private int getVersion()
	{
		checkConnection();
		int version = 0;
		try(ResultSet set = connection.prepareStatement("SELECT * from " + tableVersion).executeQuery())
		{
			if(set.next())
				version = set.getInt("version");
			return version;
		} catch(SQLException ex) {
			logSQLError("schema check/migration", ex);
			return version;
		}
	}
	private void setVersion(int version)
	{
		checkConnection();
		try
		{
			query("DELETE FROM `" + tableVersion + "`;");
			try(PreparedStatement ps = connection.prepareStatement("INSERT INTO `" + tableVersion + "` (`version`) VALUES (?);"))
			{
				ps.setInt(1, version);
				ps.executeUpdate();
			}
		} catch(SQLException ex) {
			logSQLError("schema check/migration", ex);
		}
	}
}
