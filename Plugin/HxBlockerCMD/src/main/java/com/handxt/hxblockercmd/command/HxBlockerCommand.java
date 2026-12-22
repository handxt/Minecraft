package com.handxt.hxblockercmd.command;

import com.handxt.hxblockercmd.HxBlockerCMD;
import com.handxt.hxblockercmd.util.SmallCapsUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Collectors;

public final class HxBlockerCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUB_COMMANDS = List.of(
            "list",
            "author",
            "version",
            "reload"
    );

    private final HxBlockerCMD plugin;

    public HxBlockerCommand(HxBlockerCMD plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender,
                             @NotNull Command command,
                             @NotNull String label,
                             @NotNull String[] args) {

        if (!sender.hasPermission("hxblockercmd.admin")) {
            sender.sendMessage(
                    "§c" +
                    SmallCapsUtil.convert("no permission")
            );

            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§6/hxbc list");
            sender.sendMessage("§6/hxbc author");
            sender.sendMessage("§6/hxbc version");
            sender.sendMessage("§6/hxbc reload");

            return true;
        }

        switch (args[0].toLowerCase()) {

            case "list" -> {
                sender.sendMessage(
                        "§e" +
                        SmallCapsUtil.convert("blocked commands")
                );

                plugin.getConfig()
                        .getStringList("commands")
                        .forEach(cmd ->
                                sender.sendMessage("§7- §f" + cmd)
                        );
            }

            case "author" ->
                    sender.sendMessage(
                            "§e" +
                            SmallCapsUtil.convert("author") +
                            "§7: §fhandxt"
                    );

            case "version" ->
                    sender.sendMessage(
                            "§e" +
                            SmallCapsUtil.convert("version") +
                            "§7: §f" +
                            plugin.getDescription().getVersion()
                    );

            case "reload" -> {
                plugin.reload();

                sender.sendMessage(
                        "§a" +
                        SmallCapsUtil.convert("config reloaded")
                );
            }

            default ->
                    sender.sendMessage(
                            "§c" +
                            SmallCapsUtil.convert("invalid subcommand")
                    );
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender,
                                      @NotNull Command command,
                                      @NotNull String alias,
                                      @NotNull String[] args) {

        if (!sender.hasPermission("hxblockercmd.admin")) {
            return List.of();
        }

        if (args.length == 1) {
            return SUB_COMMANDS.stream()
                    .filter(sub ->
                            sub.startsWith(args[0].toLowerCase())
                    )
                    .collect(Collectors.toList());
        }

        return List.of();
    }
}