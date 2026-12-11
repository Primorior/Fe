package com.niccholaspage.Fe.Commands;

import com.niccholaspage.Fe.API.CommandType;
import com.niccholaspage.Fe.API.SubCommand;
import com.niccholaspage.Fe.Fe;
import com.niccholaspage.Fe.FeCommands;
import com.niccholaspage.Fe.Phrases;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class HelpCommand extends SubCommand
{
	private final FeCommands command;
	public HelpCommand(Fe plugin, FeCommands command)
	{
		super(plugin, "help,?", "fe.help", "help", Phrases.COMMAND_HELP, CommandType.CONSOLE);
		this.command = command;
	}
	@Override
	public boolean onCommand(CommandSender sender, Command cmd, String commandLabel, String[] args)
	{
		plugin.send(sender, plugin.mm(plugin.getEqualMessage(Phrases.HELP.plain(), 10)));
		String operatorColor = Phrases.TERTIARY_COLOR.tag();
		String textColor = Phrases.SECONDARY_COLOR.tag();
		plugin.send(sender, plugin.mm(textColor + Phrases.HELP_ARGUMENTS.plain(operatorColor + "[]" + textColor, operatorColor + "()" + textColor)));
		for(SubCommand subcmd : this.command.getCommands())
		{
			if(subcmd.getName().equalsIgnoreCase(getName()))
				continue;
			if(!sender.hasPermission(subcmd.getPermission()))
				continue;
			if(!(sender instanceof Player) && subcmd.getCommandType() == CommandType.PLAYER)
				continue;
			plugin.send(sender, plugin.mm(this.command.parse(commandLabel, subcmd) + textColor + " - " + subcmd.getDescription().plain()));
		}
		plugin.send(sender, plugin.mm(plugin.getEndEqualMessage(27)));
		return true;
	}
}