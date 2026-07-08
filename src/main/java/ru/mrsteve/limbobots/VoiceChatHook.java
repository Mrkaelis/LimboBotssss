package ru.mrsteve.limbobots;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.Bukkit;

import java.util.UUID;

/**
 * Мягкая (soft-depend) интеграция с Simple Voice Chat
 * (https://modrepo.de/minecraft/voicechat), через официальный публичный API
 * плагина - без посредника в виде PlaceholderAPI, поэтому работает даже
 * если PlaceholderAPI не установлен.
 *
 * Регистрируется как VoicechatPlugin у самого voicechat (см. tryRegister),
 * после чего можно спрашивать статус подключения по UUID через
 * VoicechatServerApi#getConnectionOf(UUID).
 *
 * У ботов LimboBots нет реального подключения к голосовому чату (это же
 * не настоящие игроки), поэтому для них isInstalled/isDisabled всегда
 * корректно вернут false - и это ожидаемое, а не ошибочное поведение.
 */
public class VoiceChatHook {

    private final LimboBots plugin;
    private volatile VoicechatServerApi serverApi;

    public VoiceChatHook(LimboBots plugin) {
        this.plugin = plugin;
    }

    public void tryRegister() {
        if (Bukkit.getPluginManager().getPlugin("voicechat") == null) {
            return;
        }
        try {
            BukkitVoicechatService service = Bukkit.getServer().getServicesManager().load(BukkitVoicechatService.class);
            if (service == null) {
                plugin.getLogger().warning("Плагин voicechat найден, но сервис BukkitVoicechatService недоступен "
                        + "(возможно, voicechat ещё не успел проинициализироваться раньше LimboBots).");
                return;
            }
            service.registerPlugin(new InternalVoicechatPlugin());
            plugin.getLogger().info("Интеграция с Simple Voice Chat включена.");
        } catch (Throwable t) {
            plugin.getLogger().warning("Не удалось подключиться к Simple Voice Chat: " + t.getMessage());
        }
    }

    public boolean isAvailable() {
        return serverApi != null;
    }

    /**
     * true, если у игрока с данным UUID установлен клиент/мод Simple Voice Chat.
     * Для UUID ботов всегда вернёт false.
     */
    public boolean isInstalled(UUID uuid) {
        if (serverApi == null) return false;
        try {
            VoicechatConnection connection = serverApi.getConnectionOf(uuid);
            return connection != null && connection.isInstalled();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * true, если голосовой чат у игрока установлен, но отключён в настройках.
     */
    public boolean isDisabled(UUID uuid) {
        if (serverApi == null) return false;
        try {
            VoicechatConnection connection = serverApi.getConnectionOf(uuid);
            return connection != null && connection.isDisabled();
        } catch (Throwable t) {
            return false;
        }
    }

    private class InternalVoicechatPlugin implements VoicechatPlugin {
        @Override
        public String getPluginId() {
            return "limbobots";
        }

        @Override
        public void initialize(VoicechatApi api) {
            if (api instanceof VoicechatServerApi) {
                serverApi = (VoicechatServerApi) api;
            }
        }
    }
}
