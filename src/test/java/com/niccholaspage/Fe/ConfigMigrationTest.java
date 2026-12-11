package com.niccholaspage.Fe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.StringReader;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigMigrationTest
{
	private static YamlConfiguration loadOldConfig()
	{
		// Struktur einer v0-config.yml vor der Migration.
		final String yaml = """
			holdings: 55.5
			maxholdings: 1000.0
			prefix: Cash
			topsize: 5
			currency:
			  prefix: '$'
			  negative: false
			  major:
			    single: Dollar
			    multiple: Dollars
			  minor:
			    enabled: true
			    single: Cent
			    multiple: Cents
			type: mysql
			autoclean: false
			mysql:
			  host: db.example.com
			  port: 3307
			  database: eco
			  user: bob
			  password: secret
			cacheaccounts: true
			updatecheck: true
			internal:
			  do-not-touch: x
			""";
		return YamlConfiguration.loadConfiguration(new StringReader(yaml));
	}
	@Test
	void migratesV0ToV1()
	{
		final YamlConfiguration config = loadOldConfig();
		FeSettings.migrate_v0_to_v1(config);
		assertEquals(55.5, config.getDouble("settings.new-player-holdings"));
		assertEquals(1000.0, config.getDouble("settings.maximum-holdings"));
		assertEquals("Cash", config.getString("settings.prefix"));
		assertEquals(5, config.getInt("settings.show-top"));
		assertEquals("mysql", config.getString("settings.database-type"));
		assertEquals(false, config.getBoolean("settings.autoclean"));
		assertEquals("Dollar", config.getString("settings.currency.major.single"));
	}
	@Test
	void migratesMysqlConnection()
	{
		final YamlConfiguration config = loadOldConfig();
		FeSettings.migrate_v0_to_v1(config);
		assertEquals("db.example.com:3307/eco", config.getString("settings.mysql.connection.database"));
		assertEquals("bob", config.getString("settings.mysql.connection.username"));
		assertEquals("secret", config.getString("settings.mysql.connection.password"));
	}
	@Test
	void removesOldNodes()
	{
		final YamlConfiguration config = loadOldConfig();
		FeSettings.migrate_v0_to_v1(config);
		assertNull(config.getConfigurationSection("holdings"));
		assertNull(config.getConfigurationSection("mysql"));
		assertNull(config.getConfigurationSection("cacheaccounts"));
		assertNull(config.getConfigurationSection("updatecheck"));
		assertNull(config.getConfigurationSection("internal.do-not-touch"));
	}
}
