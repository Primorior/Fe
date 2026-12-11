package com.niccholaspage.Fe.API;

import com.niccholaspage.Fe.Fe;
import com.niccholaspage.Fe.Phrases;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.ChatColor;

public class FeAPI
{
	private static final MiniMessage MINI = MiniMessage.miniMessage();
	private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();
	private final Fe plugin;
	public FeAPI(Fe plugin)
	{
		this.plugin = plugin;
	}
	public double getDefaultHoldings()
	{
		return plugin.settings.getDefaultHoldings();
	}
	public double getMaxHoldings()
	{
		return plugin.settings.getMaximumHoldings();
	}
	public boolean isAutoClean()
	{
		return plugin.settings.isAutoClean();
	}
	public String getCurrencyPrefix()
	{
		return plugin.settings.getCurrencyPrefix();
	}
	public boolean isCurrencyNegative()
	{
		return plugin.settings.isCurrencyNegative();
	}
	public String getCurrencyMajorSingle()
	{
		return plugin.settings.getCurrencyMajorSingle();
	}
	public String getCurrencyMajorMultiple()
	{
		return plugin.settings.getCurrencyMajorMultiple();
	}
	public boolean isMinorCurrencyEnabled()
	{
		return plugin.settings.isMinorCurrencyEnabled();
	}
	public String getCurrencyMinorSingle()
	{
		return plugin.settings.getCurrencyMinorSingle();
	}
	public String getCurrencyMinorMultiple()
	{
		return plugin.settings.getCurrencyMinorMultiple();
	}
	public List<Account> getAccounts()
	{
		return plugin.getDB().loadAccounts();
	}
	public List<Account> getTopAccounts()
	{
		return plugin.getDB().getTopAccounts(plugin.settings.getShowTop());
	}
	public List<Account> getTopAccounts(int size)
	{
		return plugin.getDB().getTopAccounts(size);
	}
	public boolean accountExists(UUID uuid)
	{
		return plugin.getDB().accountExists(uuid);
	}
	public boolean accountExists(String name)
	{
		return plugin.getDB().accountExists(name);
	}
	public Account createAccount(UUID uuid)
	{
		return plugin.getDB().createAccount(uuid);
	}
	public Account createAccount(String name)
	{
		return plugin.getDB().createAccount(name);
	}
	public Account createAccount(UUID uuid, String name)
	{
		return plugin.getDB().createAccount(uuid, name);
	}
	public Account getAccount(UUID uuid)
	{
		return plugin.getDB().getAccount(uuid);
	}
	public Account getAccount(String name)
	{
		return plugin.getDB().getAccount(name);
	}
	public void removeAccount(Account account)
	{
		plugin.getDB().removeAccount(account);
	}
	public void clean()
	{
		plugin.getDB().cleanAccountsWithDefaultHoldings();
	}
	public String formatNoColor(double amount)
	{
		return PLAIN_TEXT.serialize(MINI.deserialize(format(amount)));
	}
	private String formatValue(double value)
	{
		boolean isWholeNumber = value == Math.round(value);
		DecimalFormatSymbols formatSymbols = new DecimalFormatSymbols(Locale.ENGLISH);
		formatSymbols.setDecimalSeparator('.');
		String pattern = isWholeNumber ? "###,###.###" : "###,##0.00";
		DecimalFormat df = new DecimalFormat(pattern, formatSymbols);
		return df.format(value);
	}
	public String format(double amount)
	{
		amount = getMoneyRounded(amount);
		String suffix = " ";
		if(isMinorCurrencyEnabled() && amount > 0.00 && amount < 1.0)
		{
			if(amount == 0.01)
				suffix += getCurrencyMinorSingle();
			else if(amount < 1.0)
				suffix += getCurrencyMinorMultiple();
			amount *= 100;
		} else
			if(amount == 1.0)
				suffix += getCurrencyMajorSingle();
			else
				suffix += getCurrencyMajorMultiple();
		if(suffix.equalsIgnoreCase(" "))
			suffix = "";
			return Phrases.SECONDARY_COLOR.tag() + getCurrencyPrefix() + Phrases.PRIMARY_COLOR.tag() + formatValue(amount) + Phrases.SECONDARY_COLOR.tag() + suffix;	}
	public double getMoneyRounded(double amount)
	{
		return roundMoney(amount);
	}
	/**
	 * Rundet auf zwei Nachkommastellen. Fest verdrahtetes englisches Locale,
	 * damit Dezimaltrenner nicht je nach Server-Locale brechen.
	 */
	public static double roundMoney(double amount)
	{
		DecimalFormat twoDForm = new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ENGLISH));
		return Double.valueOf(twoDForm.format(amount));
	}
	public String formatNoColor(Account account)
	{
		return PLAIN_TEXT.serialize(MINI.deserialize(format(account)));
	}
	public String format(Account account)
	{
		return format(account.getMoney());
	}
	public void printDebugStackTrace()
	{
		if(plugin.settings.debug())
		{
			final String prefix = "[" + plugin.getName() + "]";
			final StringBuilder sb = new StringBuilder(prefix);
			sb.append("[DEBUG] An API method was invoked from the path:").append(System.lineSeparator());
			for(StackTraceElement ste : Thread.currentThread().getStackTrace())
			{
				final String className = ste.getClassName();
				if(!className.equals(FeAPI.class.getName())
					&& !className.equals(Thread.class.getName())
					)
					sb.append(prefix).append("[DEBUG] ")
						.append(className.startsWith(Fe.class.getPackage().getName()) ? ChatColor.GREEN : ChatColor.GRAY)
						.append(ste.toString())
						.append(System.lineSeparator());
			}
			plugin.getServer().getConsoleSender().sendMessage(sb.toString());
		}
	}
}
