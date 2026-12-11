package de.hack;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class HackPlugin extends JavaPlugin implements Listener {

    private NamespacedKey hackedKey;
    private final Map<UUID, String> hacked = new HashMap<>();
    private final Set<UUID> disabled = new HashSet<>();
    private final List<NamespacedKey> recipeKeys = new ArrayList<>();

    @Override
    public void onEnable() {
        hackedKey = new NamespacedKey(this, "hacked_weapon");
        loadHacked();
        registerRecipes();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("HackPlugin aktiviert!");
    }

    // ---------- Speichern / Laden ----------

    private void loadHacked() {
        ConfigurationSection sec = getConfig().getConfigurationSection("hacked");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            hacked.put(UUID.fromString(key), sec.getString(key));
        }
    }

    private void saveHacked() {
        getConfig().set("hacked", null);
        for (Map.Entry<UUID, String> e : hacked.entrySet()) {
            getConfig().set("hacked." + e.getKey(), e.getValue());
        }
        saveConfig();
    }

    // ---------- Waffen & Rezepte ----------

    private ItemStack createWeapon(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.RED));
        meta.getPersistentDataContainer().set(hackedKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isHackedWeapon(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(hackedKey, PersistentDataType.BYTE);
    }

    private void registerRecipes() {
        addRecipe("hacked_mace", Material.MACE, "Hacked Mace");

        Material spear = Material.matchMaterial("NETHERITE_SPEAR");
        if (spear != null) {
            addRecipe("hacked_spear", spear, "Hacked Spear");
        } else {
            getLogger().warning("Netherite-Speer nicht gefunden - kein Spear-Rezept.");
        }
    }

    private void addRecipe(String id, Material weapon, String name) {
        NamespacedKey key = new NamespacedKey(this, id);
        ShapedRecipe recipe = new ShapedRecipe(key, createWeapon(weapon, name));
        recipe.shape(" S ", "NWN", " N ");
        recipe.setIngredient('S', Material.NETHER_STAR);
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        recipe.setIngredient('W', weapon);
        Bukkit.addRecipe(recipe);
        recipeKeys.add(key);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        e.getPlayer().discoverRecipes(recipeKeys);
    }

    // ---------- Hack-Mechanik ----------

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null) return;
        if (!isHackedWeapon(killer.getInventory().getItemInMainHand())) return;

        hacked.put(victim.getUniqueId(), victim.getName());
        saveHacked();
        killer.sendMessage(Component.text("Du hast " + victim.getName() + " gehackt!", NamedTextColor.GREEN));

        Bukkit.getScheduler().runTask(this, () ->
                victim.kick(Component.text("Du wurdest gehackt!", NamedTextColor.RED)));
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (hacked.containsKey(event.getUniqueId())) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Du wurdest gehackt und kannst nicht joinen!", NamedTextColor.RED));
        }
    }

    // ---------- Disable: Spieler kann nichts machen ----------

    private boolean isDisabled(Player p) {
        return disabled.contains(p.getUniqueId());
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (!isDisabled(e.getPlayer())) return;
        if (e.getTo() != null && (e.getFrom().getX() != e.getTo().getX()
                || e.getFrom().getY() != e.getTo().getY()
                || e.getFrom().getZ() != e.getTo().getZ())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && isDisabled(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (isDisabled(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && isDisabled(p)) e.setCancelled(true);
    }

    // ---------- Befehle ----------

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("Benutzung: /hack <list|kick|invite|disable|enable>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "list" -> {
                if (hacked.isEmpty()) {
                    sender.sendMessage(Component.text("Noch niemand gehackt.", NamedTextColor.GRAY));
                    return true;
                }
                sender.sendMessage(Component.text("--- Gehackte Spieler ---", NamedTextColor.GOLD));
                for (Map.Entry<UUID, String> e : hacked.entrySet()) {
                    boolean online = Bukkit.getPlayer(e.getKey()) != null;
                    sender.sendMessage(Component.text(e.getValue() + " - ", NamedTextColor.WHITE)
                            .append(online
                                    ? Component.text("online", NamedTextColor.GREEN)
                                    : Component.text("offline", NamedTextColor.RED)));
                }
            }

            case "kick" -> {
                UUID id = findHacked(args, sender);
                if (id == null) return true;
                Player target = Bukkit.getPlayer(id);
                if (target != null) {
                    target.kick(Component.text("Du wurdest gehackt!", NamedTextColor.RED));
                }
                sender.sendMessage(Component.text(hacked.get(id) + " wurde gekickt.", NamedTextColor.GREEN));
            }

            case "invite" -> {
                UUID id = findHacked(args, sender);
                if (id == null) return true;
                String name = hacked.remove(id);
                disabled.remove(id);
                saveHacked();
                sender.sendMessage(Component.text(name + " darf wieder joinen.", NamedTextColor.GREEN));
            }

            case "disable" -> {
                Player target = findOnline(args, sender);
                if (target == null) return true;
                disabled.add(target.getUniqueId());
                sender.sendMessage(Component.text(target.getName() + " ist jetzt deaktiviert.", NamedTextColor.RED));
            }

            case "enable" -> {
                Player target = findOnline(args, sender);
                if (target == null) return true;
                disabled.remove(target.getUniqueId());
                sender.sendMessage(Component.text(target.getName() + " ist wieder aktiv.", NamedTextColor.GREEN));
            }

            default -> sender.sendMessage("Unbekannter Befehl.");
        }
        return true;
    }

    private UUID findHacked(String[] args, CommandSender sender) {
        if (args.length < 2) {
            sender.sendMessage("Bitte einen Spielernamen angeben!");
            return null;
        }
        for (Map.Entry<UUID, String> e : hacked.entrySet()) {
            if (e.getValue().equalsIgnoreCase(args[1])) return e.getKey();
        }
        sender.sendMessage("Dieser Spieler ist nicht auf der Hack-Liste.");
        return null;
    }

    private Player findOnline(String[] args, CommandSender sender) {
        if (args.length < 2) {
            sender.sendMessage("Bitte einen Spielernamen angeben!");
            return null;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) sender.sendMessage("Spieler nicht online.");
        return target;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("list", "kick", "invite", "disable", "enable");
        }
        if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "kick": case "invite": return new ArrayList<>(hacked.values());
                case "disable": case "enable":
                    return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            }
        }
        return List.of();
    }
}
