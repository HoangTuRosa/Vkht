package vn.smp.vkht;

import org.bukkit.event.*;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;

/** Giới hạn chế tạo và chặn dùng vũ khí huyền thoại làm nguyên liệu. */
final class CraftGuard implements Listener {
    private final VKHT plugin;

    CraftGuard(VKHT plugin) { this.plugin = plugin; }

    @EventHandler
    public void prepare(PrepareItemCraftEvent e) {
        String result = plugin.idOf(e.getInventory().getResult());
        boolean usesLegendary = Arrays.stream(e.getInventory().getMatrix()).anyMatch(i -> plugin.idOf(i) != null);
        if (usesLegendary || (result != null && plugin.isTaken(result))) e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void craft(CraftItemEvent e) {
        String id = plugin.idOf(e.getRecipe().getResult());
        if (id == null) return;
        // Chỉ cho bấm chuột thường để không bị tính sai khi shift-click hoặc túi đầy
        ItemStack cursor = e.getCursor();
        if (plugin.isTaken(id) || (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT)
                || (cursor != null && !cursor.getType().isAir())) {
            e.setCancelled(true);
            return;
        }
        plugin.setCrafted(id, e.getWhoClicked().getName());
        plugin.getServer().broadcast(net.kyori.adventure.text.Component.text(
                "§6" + e.getWhoClicked().getName() + " đã rèn được " + plugin.weapon(id).getString("name") + "!"));
    }

    @EventHandler
    public void crafter(CrafterCraftEvent e) {
        if (plugin.idOf(e.getResult()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void smithing(PrepareSmithingEvent e) {
        if (plugin.idOf(e.getInventory().getInputEquipment()) != null) e.setResult(null);
    }

    @EventHandler
    public void grindstone(org.bukkit.event.inventory.PrepareGrindstoneEvent e) {
        if (Arrays.stream(e.getInventory().getContents()).anyMatch(i -> plugin.idOf(i) != null)) e.setResult(null);
    }
}
