package vn.smp.vkht;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class VKHT extends JavaPlugin {
    NamespacedKey key;
    private File craftedFile;
    private YamlConfiguration crafted;
    private final List<NamespacedKey> recipes = new ArrayList<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        key = new NamespacedKey(this, "weapon");
        craftedFile = new File(getDataFolder(), "crafted.yml");
        crafted = YamlConfiguration.loadConfiguration(craftedFile);
        registerRecipes();
        Abilities abilities = new Abilities(this);
        getServer().getPluginManager().registerEvents(abilities, this);
        getServer().getPluginManager().registerEvents(new CraftGuard(this), this);
    }

    ConfigurationSection weapon(String id) {
        return getConfig().getConfigurationSection("weapons." + id);
    }

    Set<String> ids() {
        return getConfig().getConfigurationSection("weapons").getKeys(false);
    }

    String idOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id != null && weapon(id) != null ? id : null;
    }

    ItemStack create(String id) {
        ConfigurationSection w = weapon(id);
        ItemStack item = new ItemStack(Material.valueOf(w.getString("material")));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(w.getString("name"), NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text(w.getString("description"), NamedTextColor.GRAY),
                Component.text("Hồi chiêu: " + w.getInt("cooldown") + " giây", NamedTextColor.DARK_GRAY)));
        meta.setItemModel(new NamespacedKey("kingmc", id));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    private void registerRecipes() {
        recipes.forEach(Bukkit::removeRecipe);
        recipes.clear();
        for (String id : ids()) {
            ConfigurationSection w = weapon(id);
            if (!w.getBoolean("craftable")) continue;
            NamespacedKey k = new NamespacedKey(this, id);
            ShapedRecipe r = new ShapedRecipe(k, create(id));
            r.shape(" N ", "NCN", " B ");
            r.setIngredient('N', Material.NETHERITE_INGOT);
            r.setIngredient('C', Material.valueOf(w.getString("core")));
            r.setIngredient('B', Material.valueOf(w.getString("material")));
            Bukkit.addRecipe(r);
            recipes.add(k);
        }
    }

    boolean isTaken(String id) {
        return getConfig().getBoolean("one-per-server") && crafted.contains(id);
    }

    void setCrafted(String id, String player) {
        crafted.set(id, player);
        try {
            crafted.save(craftedFile);
        } catch (IOException e) {
            getLogger().severe("Không lưu được crafted.yml: " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0 || a[0].equalsIgnoreCase("list")) {
            for (String id : ids()) {
                ConfigurationSection w = weapon(id);
                s.sendMessage("§6" + w.getString("name") + " §7(" + id + ") - lõi: " + w.getString("core")
                        + (isTaken(id) ? " §c[đã có chủ: " + crafted.getString(id) + "]" : ""));
            }
            return true;
        }
        if (!s.hasPermission("vkht.admin")) {
            s.sendMessage("§cBạn không có quyền.");
            return true;
        }
        if (a[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            registerRecipes();
            s.sendMessage("§aĐã tải lại.");
        } else if (a[0].equalsIgnoreCase("reset") && a.length > 1) {
            setCrafted(a[1], null);
            s.sendMessage("§aĐã cho phép chế lại " + a[1]);
        } else if (a[0].equalsIgnoreCase("give") && a.length > 1 && weapon(a[1]) != null) {
            Player p = a.length > 2 ? Bukkit.getPlayer(a[2]) : (s instanceof Player self ? self : null);
            if (p == null) {
                s.sendMessage("§cKhông tìm thấy người chơi.");
                return true;
            }
            p.getInventory().addItem(create(a[1])).values()
                    .forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        } else {
            return false;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) return List.of("list", "give", "reset", "reload");
        if (a.length == 2) return ids().stream().filter(i -> i.startsWith(a[1])).toList();
        return null;
    }
}
