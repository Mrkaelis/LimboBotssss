package ru.mrsteve.limbobots;

import org.bukkit.ChatColor;

/**
 * Собирает итоговый текст отображения бота (таб/чат) на основе
 * настраиваемого формата из config.yml (tab-format, chat.format),
 * подставляя плейсхолдеры %voicechat_installed%, %luckperms-prefix%, %bot_name%.
 */
public class FormatUtil {

    private static final String TOKEN_NAME = "%bot_name%";

    private final LimboBots plugin;

    public FormatUtil(LimboBots plugin) {
        this.plugin = plugin;
    }

    private String rawTabFormat() {
        return plugin.getConfig().getString("tab-format", " %voicechat_installed% &f%luckperms-prefix%&7 %bot_name%");
    }

    private String voiceChatStatus(Bot bot) {
        boolean installed = plugin.getVoiceChatHook().isInstalled(bot.getUuid());
        String key = installed ? "voicechat.installed-symbol" : "voicechat.not-installed-symbol";
        return plugin.getConfig().getString(key, "");
    }

    private String luckPermsPrefix(Bot bot) {
        Rank rank = bot.getRank();
        return rank != null ? rank.getPrefix() : "";
    }

    /**
     * Строка отображения бота для ТАБА (иконка voicechat + ранг + имя).
     */
    public String buildFullDisplay(Bot bot) {
        String result = rawTabFormat()
                .replace("%voicechat_installed%", voiceChatStatus(bot))
                .replace("%luckperms-prefix%", luckPermsPrefix(bot))
                .replace(TOKEN_NAME, bot.getName());
        return ChatColor.translateAlternateColorCodes('&', result);
    }

    /**
     * Строка отображения бота для ЧАТА (ранг + имя, БЕЗ иконки voicechat -
     * по просьбе не показывать статус войсчата в чате, только в табе).
     */
    public String buildChatDisplay(Bot bot) {
        String result = rawTabFormat()
                .replace("%voicechat_installed%", "")
                .replace("%luckperms-prefix%", luckPermsPrefix(bot))
                .replace(TOKEN_NAME, bot.getName());
        // после удаления иконки voicechat в её месте остаётся "дыра" из
        // соседних пробелов формата - схлопываем их в один и подрезаем края
        result = result.replaceAll(" {2,}", " ").trim();
        return ChatColor.translateAlternateColorCodes('&', result);
    }

    /**
     * Разбивает формат на "префикс команды" (всё до %bot_name%) и
     * "суффикс команды" (всё после) — используется для скорборд-команды,
     * т.к. само имя бота в табе рисуется отдельно клиентом (см. TabListManager,
     * который дополнительно красит само имя в серый через team.setColor).
     */
    public String[] buildTeamPrefixSuffix(Bot bot) {
        String withoutName = rawTabFormat()
                .replace("%voicechat_installed%", voiceChatStatus(bot))
                .replace("%luckperms-prefix%", luckPermsPrefix(bot));

        int idx = withoutName.indexOf(TOKEN_NAME);
        String prefixPart = idx >= 0 ? withoutName.substring(0, idx) : withoutName;
        String suffixPart = idx >= 0 ? withoutName.substring(idx + TOKEN_NAME.length()) : "";

        prefixPart = ChatColor.translateAlternateColorCodes('&', prefixPart);
        suffixPart = ChatColor.translateAlternateColorCodes('&', suffixPart);

        return new String[]{prefixPart, suffixPart};
    }

    /**
     * Собирает полную строку чата бота: "%prefix%<разделитель>%message%",
     * используя настраиваемый chat.format.
     */
    public String buildChatLine(Bot bot, String message) {
        String prefix = buildChatDisplay(bot);
        String format = plugin.getConfig().getString("chat.format", "%prefix%&r&7: &f%message%");
        String result = format
                .replace("%prefix%", prefix)
                .replace("%message%", message);
        return ChatColor.translateAlternateColorCodes('&', result);
    }
}
