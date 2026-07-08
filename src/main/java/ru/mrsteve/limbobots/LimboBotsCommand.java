package ru.mrsteve.limbobots;

import net.minecraft.server.v1_16_R3.EnumItemSlot;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LimboBotsCommand implements CommandExecutor, TabCompleter {

    private final LimboBots plugin;

    public LimboBotsCommand(LimboBots plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("limbobots.admin")) {
            sender.sendMessage(ChatColor.RED + "У вас нет прав на использование этой команды.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "add":
                handleAdd(sender, args);
                break;
            case "remove":
                handleRemove(sender, args);
                break;
            case "clear":
                plugin.getBotManager().clearBots();
                sender.sendMessage(ChatColor.GREEN + "Все боты удалены.");
                break;
            case "list":
                handleList(sender);
                break;
            case "tp":
                handleTeleport(sender, args);
                break;
            case "equip":
                handleEquip(sender, args);
                break;
            case "start":
                handleMovement(sender, args, true);
                break;
            case "stop":
                handleMovement(sender, args, false);
                break;
            case "rank":
                handleRank(sender, args);
                break;
            case "ranks":
                handleRanks(sender);
                break;
            default:
                sendHelp(sender);
        }
        return true;
    }

    private void handleAdd(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Использование: /limbobots add <количество>");
            return;
        }
        int amount = parseInt(sender, args[1]);
        if (amount <= 0) return;

        int added = plugin.getBotManager().addBots(amount);
        sender.sendMessage(ChatColor.GREEN + "Добавлено ботов: " + added
                + ChatColor.GRAY + " (всего сейчас: " + plugin.getBotManager().getBotCount() + ")");
    }

    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Использование: /limbobots remove <количество>");
            return;
        }
        int amount = parseInt(sender, args[1]);
        if (amount <= 0) return;

        int removed = plugin.getBotManager().removeBots(amount);
        sender.sendMessage(ChatColor.GREEN + "Удалено ботов: " + removed
                + ChatColor.GRAY + " (осталось: " + plugin.getBotManager().getBotCount() + ")");
    }

    private void handleList(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "Активные боты (" + plugin.getBotManager().getBotCount() + "):");
        for (Bot bot : plugin.getBotManager().getAllBots()) {
            String status = bot.isAlive() ? ChatColor.GREEN + "жив" : ChatColor.RED + "мёртв";
            String rank = bot.getRank() != null ? bot.getRank().getGroupName() : "-";
            sender.sendMessage(ChatColor.YELLOW + " - " + bot.getName()
                    + ChatColor.GRAY + " [" + status + ChatColor.GRAY + ", ранг: " + rank + ", hp: " + bot.getHp() + "]");
        }
    }

    private void handleTeleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Эту команду может использовать только игрок.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Использование: /limbobots tp <имя_бота>");
            return;
        }
        Bot bot = plugin.getBotManager().getBot(args[1]);
        if (bot == null) {
            sender.sendMessage(ChatColor.RED + "Бот с именем '" + args[1] + "' не найден.");
            return;
        }
        ((Player) sender).teleport(bot.getLocation());
        sender.sendMessage(ChatColor.GREEN + "Вы телепортированы к боту " + bot.getName());
    }

    private void handleEquip(CommandSender sender, String[] args) {
        if (args.length == 2) {
            handleQuickEquip(sender, args[1]);
            return;
        }

        if (args.length < 4) {
            sender.sendMessage(ChatColor.RED + "Использование:");
            sender.sendMessage(ChatColor.RED + "  /limbobots equip <слот>"
                    + ChatColor.GRAY + " - надеть предмет из руки на ближайшего бота");
            sender.sendMessage(ChatColor.RED + "  /limbobots equip <имя_бота> <слот> <предмет>"
                    + ChatColor.GRAY + " - явно указать бота и предмет");
            sender.sendMessage(ChatColor.GRAY + "Слоты: head, chest, legs, feet, hand, offhand");
            return;
        }
        Bot bot = plugin.getBotManager().getBot(args[1]);
        if (bot == null) {
            sender.sendMessage(ChatColor.RED + "Бот с именем '" + args[1] + "' не найден.");
            return;
        }

        Material material;
        try {
            material = Material.valueOf(args[3].toUpperCase());
        } catch (IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + "Неизвестный предмет: " + args[3]);
            return;
        }

        EnumItemSlot slot = parseSlot(args[2]);
        if (slot == null) {
            sender.sendMessage(ChatColor.RED + "Неизвестный слот: " + args[2]
                    + ChatColor.GRAY + " (head, chest, legs, feet, hand, offhand)");
            return;
        }

        bot.equip(slot, new ItemStack(material));
        sender.sendMessage(ChatColor.GREEN + "Предмет " + material + " надет на бота " + bot.getName());
    }

    /**
     * Быстрый режим: /limbobots equip <слот> - надевает предмет, который
     * игрок держит в основной руке, на ближайшего к нему бота.
     */
    private void handleQuickEquip(CommandSender sender, String slotArg) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Эту форму команды может использовать только игрок "
                    + "(нужно стоять рядом с ботом и держать предмет в руке).");
            return;
        }
        Player player = (Player) sender;

        EnumItemSlot slot = parseSlot(slotArg);
        if (slot == null) {
            sender.sendMessage(ChatColor.RED + "Неизвестный слот: " + slotArg
                    + ChatColor.GRAY + " (head, chest, legs, feet, hand, offhand)");
            return;
        }

        ItemStack handItem = player.getInventory().getItemInMainHand();
        if (handItem == null || handItem.getType() == Material.AIR) {
            sender.sendMessage(ChatColor.RED + "Возьмите в руку предмет, который хотите надеть на бота.");
            return;
        }

        double radius = plugin.getConfig().getDouble("equip-nearby-radius", 5.0);
        Bot nearest = findNearestBot(player, radius);
        if (nearest == null) {
            sender.sendMessage(ChatColor.RED + "Рядом (в радиусе " + (int) radius + " блоков) нет ни одного бота.");
            return;
        }

        nearest.equip(slot, handItem.clone());
        sender.sendMessage(ChatColor.GREEN + "Предмет " + handItem.getType() + " надет на ближайшего бота " + nearest.getName());
    }

    private Bot findNearestBot(Player player, double radius) {
        Bot nearest = null;
        double bestDist = radius;
        for (Bot bot : plugin.getBotManager().getAllBots()) {
            if (bot.getLocation().getWorld() == null || !bot.getLocation().getWorld().equals(player.getWorld())) continue;
            double dist = bot.getLocation().distance(player.getLocation());
            if (dist <= bestDist) {
                bestDist = dist;
                nearest = bot;
            }
        }
        return nearest;
    }

    private void handleRank(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Использование: /limbobots rank <имя_бота> <группа_luckperms>");
            sender.sendMessage(ChatColor.GRAY + "Список доступных групп: /limbobots ranks");
            return;
        }
        String botName = args[1];
        String group = args[2];

        boolean ok = plugin.getBotManager().assignRank(botName, group);
        if (!ok) {
            sender.sendMessage(ChatColor.RED + "Бот с именем '" + botName + "' не найден.");
            return;
        }
        if (!plugin.getLuckPermsHook().isAvailable()) {
            sender.sendMessage(ChatColor.YELLOW + "LuckPerms не установлен — префикс будет пустым, "
                    + "но сортировка/вес всё равно применятся (вес по умолчанию 0).");
        }
        sender.sendMessage(ChatColor.GREEN + "Боту " + botName + " назначена привилегия '" + group + "'.");
    }

    private void handleRanks(CommandSender sender) {
        if (!plugin.getLuckPermsHook().isAvailable()) {
            sender.sendMessage(ChatColor.RED + "LuckPerms не установлен на сервере.");
            return;
        }
        List<String> groups = plugin.getLuckPermsHook().getGroupNames();
        sender.sendMessage(ChatColor.GOLD + "Доступные группы LuckPerms:");
        for (String g : groups) {
            sender.sendMessage(ChatColor.YELLOW + " - " + g);
        }
    }

    private void handleMovement(CommandSender sender, String[] args, boolean enable) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Использование: /limbobots " + (enable ? "start" : "stop") + " <имя_бота>");
            return;
        }
        boolean ok = plugin.getBotManager().setMovementEnabled(args[1], enable);
        if (!ok) {
            sender.sendMessage(ChatColor.RED + "Бот с именем '" + args[1] + "' не найден.");
            return;
        }
        sender.sendMessage(ChatColor.GREEN + "Бот " + args[1] + (enable
                ? " снова ходит самостоятельно."
                : " остановлен и больше не ходит сам (пока не введёте /limbobots start)."));
    }

    private EnumItemSlot parseSlot(String input) {
        switch (input.toLowerCase()) {
            case "head": return EnumItemSlot.HEAD;
            case "chest": return EnumItemSlot.CHEST;
            case "legs": return EnumItemSlot.LEGS;
            case "feet": return EnumItemSlot.FEET;
            case "hand": return EnumItemSlot.MAINHAND;
            case "offhand": return EnumItemSlot.OFFHAND;
            default: return null;
        }
    }

    private int parseInt(CommandSender sender, String raw) {
        try {
            int value = Integer.parseInt(raw);
            if (value <= 0) {
                sender.sendMessage(ChatColor.RED + "Количество должно быть больше нуля.");
                return -1;
            }
            return value;
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "'" + raw + "' не является числом.");
            return -1;
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "===== LimboBots (автор: MrSteve) =====");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots add <количество>" + ChatColor.GRAY + " - добавить ботов");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots remove <количество>" + ChatColor.GRAY + " - удалить N ботов");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots clear" + ChatColor.GRAY + " - удалить всех ботов");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots list" + ChatColor.GRAY + " - список ботов");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots tp <имя>" + ChatColor.GRAY + " - телепортироваться к боту");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots equip <слот>" + ChatColor.GRAY + " - надеть предмет из руки на ближайшего бота");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots equip <имя> <слот> <предмет>" + ChatColor.GRAY + " - надеть предмет явно");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots start|stop <имя>" + ChatColor.GRAY + " - разрешить/остановить самостоятельную ходьбу");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots rank <имя> <группа>" + ChatColor.GRAY + " - назначить привилегию");
        sender.sendMessage(ChatColor.YELLOW + "/limbobots ranks" + ChatColor.GRAY + " - список групп LuckPerms");
        sender.sendMessage(ChatColor.GRAY + "Обычная команда /tp <имя_бота> тоже работает (если tp-override включён).");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.addAll(Arrays.asList("add", "remove", "clear", "list", "tp", "equip", "start", "stop", "rank", "ranks"));
        } else if (args.length == 2 && Arrays.asList("tp", "equip", "start", "stop", "rank").contains(args[0].toLowerCase())) {
            if (args[0].equalsIgnoreCase("equip")) {
                completions.addAll(Arrays.asList("head", "chest", "legs", "feet", "hand", "offhand"));
            }
            for (Bot bot : plugin.getBotManager().getAllBots()) {
                completions.add(bot.getName());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("equip")) {
            completions.addAll(Arrays.asList("head", "chest", "legs", "feet", "hand", "offhand"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("rank")) {
            completions.addAll(plugin.getLuckPermsHook().getGroupNames());
        }

        String current = args.length > 0 ? args[args.length - 1].toLowerCase() : "";
        List<String> filtered = new ArrayList<>();
        for (String c : completions) {
            if (c.toLowerCase().startsWith(current)) {
                filtered.add(c);
            }
        }
        return filtered;
    }
}
