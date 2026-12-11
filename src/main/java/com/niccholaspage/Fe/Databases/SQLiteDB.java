package com.niccholaspage.Fe.Databases;

import com.niccholaspage.Fe.API.Account;
import com.niccholaspage.Fe.Fe;
import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.bukkit.configuration.ConfigurationSection;

public class SQLiteDB extends DatabaseSQL
{
	public SQLiteDB(Fe plugin)
	{
		super(plugin, false);
	}
	@Override
	public String getName()
	{
		return "SQLite";
	}
	@Override
	public boolean isAsync()
	{
		return false;
	}
	@Override
	public Connection getNewConnection()
	{
		try
		{
			Class.forName("org.sqlite.JDBC");
			return DriverManager.getConnection(
				"jdbc:sqlite:" + new File(plugin.getDataFolder(), "database.db").getAbsolutePath());
		} catch(ClassNotFoundException | SQLException e) {
			plugin.getLogger().severe("Could not open SQLite database: " + e.getMessage());
			return null;
		}
	}
	@Override
	public void getConfigDefaults(ConfigurationSection section)
	{
	}
	@Override
	protected PreparedStatement getSaveStatement(Account account) throws SQLException
	{
		PreparedStatement ps;
		if(account.getUUID() != null)
		{
			ps = connection.prepareStatement("INSERT OR REPLACE INTO `" + tableAccounts + "` (`" + columnAccountsUser + "`, `" + columnAccountsUUID + "`, `" + columnAccountsMoney + "`) VALUES (?, ?, ?);");
			ps.setString(1, account.getName());
			ps.setString(2, account.getUUID().toString());
			ps.setDouble(3, account.getMoney());
		} else {
			ps = connection.prepareStatement("INSERT OR REPLACE INTO `" + tableAccounts + "` (`" + columnAccountsUser + "`, `" + columnAccountsMoney + "`) VALUES (?, ?);");
			ps.setString(1, account.getName());
			ps.setDouble(2, account.getMoney());
		}
		return ps;
	}
}
