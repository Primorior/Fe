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
	protected Connection connection;
	protected abstract Connection getNewConnection();
	protected abstract PreparedStatement getSaveStatement(Account account) throws SQLException;

	public DatabaseSQL(Fe plugin, boolean supportsModification)
	{
		super(plugin);
		this.supportsModification = supportsModification;
		plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					if(connection != null && !connection.isClosed())
						connection.createStatement().execute("/* ping */ SELECT 1;");
				} catch(SQLException e) {
					connection = getNewConnection();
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
	public void close()
	{
		try
		{
			if(connection != null)
				connection.close();
		} catch(SQLException ex) {
			System.err.println(ex);
		}
	}
	@Override
	public List<Account> loadAccounts()
	{
		checkConnection();
		try(ResultSet set = connection.createStatement().executeQuery("SELECT * FROM `" + tableAccounts + "`;"))
		{
			while(set.next())
				fromResultSet(set);
		} catch(SQLException ex) {
			System.err.println(ex);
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
	public void saveAccount(Account account)
	{
		checkConnection();
		try(PreparedStatement ps = getSaveStatement(account))
		{
			ps.executeUpdate();
		} catch(SQLException ex) {
			System.err.println(ex);
		}
	}
	@Override
	public void reloadAccount(Account account)
	{
		checkConnection();
		final UUID uuid = account.getUUID();
		final String query = uuid != null
			? "SELECT * FROM `" + tableAccounts + "` WHERE `" + columnAccountsUUID + "` = ?;"
			: "SELECT * FROM `" + tableAccounts + "` WHERE `" + columnAccountsUser + "` = ?;";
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
			System.err.println(ex);
		}
	}
	@Override
	public void removeAccount(Account account)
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
			System.err.println(ex);
		}
	}
	@Override
	public void cleanAccountsWithDefaultHoldings()
	{
		checkConnection();
		final String query = "DELETE FROM `" + tableAccounts + "` WHERE `" + columnAccountsMoney + "` = ?;";
		try(PreparedStatement ps = connection.prepareStatement(query))
		{
			ps.setDouble(1, plugin.api.getDefaultHoldings());
			ps.executeUpdate();
		} catch(SQLException ex) {
			System.err.println(ex);
		}
	}
	@Override
	public void removeAllAccounts()
	{
		checkConnection();
		try
		{
			query("DELETE FROM `" + tableAccounts + "`;");
		} catch(SQLException ex) {
			System.err.println(ex);
		}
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
				if(supportsModification)
				{
					// Add `id` column
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD COLUMN `id` INT UNSIGNED NOT NULL AUTO_INCREMENT FIRST, ADD PRIMARY KEY (`id`), ADD UNIQUE INDEX `id_UNIQUE` (`id` ASC);");
					} catch(SQLException ex) {
						if(!ex.getMessage().contains("already exists"))
							System.err.println(ex);
					}
					// Add UNIQUE KEY for UUID
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD UNIQUE INDEX `uuid_UNIQUE` (`" + columnAccountsUUID + "` ASC);");
					} catch(SQLException ex) {
						if(!ex.getMessage().contains("already exists"))
							System.err.println(ex);
					}
					// Add UNIQUE KEY for nickname
					try
					{
						query("ALTER TABLE `" + tableAccounts + "` ADD UNIQUE INDEX `name_UNIQUE` (`" + columnAccountsUser + "` ASC);");
					} catch(SQLException ex) {
						if(!ex.getMessage().contains("already exists"))
							System.err.println(ex);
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
							System.err.println(ex);
						}
						setVersion(1);
					}
				} else
					setVersion(1);
			}
		} catch(SQLException ex) {
			System.err.println(ex);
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
			System.err.println(ex);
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
			System.err.println(ex);
		}
	}
}
