package com.kixmc.PE.commands;

import com.kixmc.PE.config.ConfigVarLoader;
import com.kixmc.PE.core.PrettierExplosions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public class PrettierExplosionsCommand implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (cmd.getLabel().equalsIgnoreCase("prettierexplosions")) {
            if (args.length != 1) {
                sender.sendMessage(Component.text(
                        "MvndiPrettierExplosions by kixmc: v" + PrettierExplosions.get().getPluginMeta().getVersion(),
                        NamedTextColor.AQUA
                ));
                if (sender.hasPermission("prettierexplosions.reload")) {
                    sender.sendMessage(Component.text("Reload config with /" + label + " reload", NamedTextColor.GRAY));
                }
            } else if (args[0].equalsIgnoreCase("reload")) {
                if (!sender.hasPermission("prettierexplosions.reload")) {
                    sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
                    return true;
                }
                PrettierExplosions.get().reloadConfig();
                ConfigVarLoader.update();
                PrettierExplosions.get().onConfigReloaded();
                sender.sendMessage(Component.text("Reloaded config!", NamedTextColor.GREEN));
                return true;
            } else {
                sender.sendMessage(Component.text("/" + label + " reload", NamedTextColor.RED));
                return true;
            }
        }
        return true;
    }
}
