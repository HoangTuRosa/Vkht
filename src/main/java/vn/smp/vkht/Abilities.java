package vn.smp.vkht;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

final class Abilities implements Listener {
    private final VKHT plugin;
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Set<UUID> mining = new HashSet<>();

    Abilities(VKHT plugin) { this.plugin = plugin; }

    private boolean ready(Player p, String id) {
        String k = p.getUniqueId() + id;
        long now = System.currentTimeMillis();
        long left = cooldowns.getOrDefault(k, 0L) - now;
        if (left > 0) {
            p.sendActionBar(Component.text("§cChờ " + (left / 1000 + 1) + " giây"));
            return false;
        }
        cooldowns.put(k, now + plugin.weapon(id).getInt("cooldown") * 1000L);
        return true;
    }

    /** Gây sát thương qua sự kiện của server, để plugin bảo vệ vùng có thể chặn. */
    private boolean hit(Player p, LivingEntity t, double damage) {
        if (t.equals(p) || (t instanceof Player && !t.getWorld().getPVP())) return false;
        double before = t.getHealth() + t.getAbsorptionAmount();
        t.damage(damage, p);
        return t.getHealth() + t.getAbsorptionAmount() < before;
    }

    private List<LivingEntity> near(Location at, double r) {
        return new ArrayList<>(at.getNearbyLivingEntities(r).stream()
                .filter(e -> !(e instanceof ArmorStand)).toList());
    }

    private LivingEntity aimed(Player p, double range) {
        return p.getTargetEntity((int) range) instanceof LivingEntity l ? l : null;
    }

    private void effect(LivingEntity e, PotionEffectType type, int seconds, int level) {
        e.addPotionEffect(new PotionEffect(type, seconds * 20, level));
    }

    @EventHandler
    public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        // Bấm vào rương, cửa... thì không tung chiêu
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()) return;
        String id = plugin.idOf(e.getItem());
        if (id == null) return;
        String type = plugin.weapon(id).getString("material");
        if (type.equals("BOW") || type.equals("CROSSBOW") || id.equals("war_pickaxe")) return;
        e.setCancelled(true); // không lột gỗ / cày đất
        Player p = e.getPlayer();
        if (!ready(p, id)) return;

        double dmg = plugin.weapon(id).getDouble("damage");
        Location loc = p.getLocation();
        Vector dir = loc.getDirection();
        World world = p.getWorld();

        switch (id) {
            case "midas_sword" -> {
                effect(p, PotionEffectType.ABSORPTION, 15, 2);
                effect(p, PotionEffectType.LUCK, 30, 1);
                world.spawnParticle(Particle.WAX_ON, loc.add(0, 1, 0), 40, .6, .8, .6);
            }
            case "excalibur" -> {
                Set<LivingEntity> done = new HashSet<>();
                for (int i = 1; i <= 8; i++) {
                    Location at = p.getEyeLocation().add(dir.clone().multiply(i));
                    if (!at.getBlock().isPassable()) break;
                    world.spawnParticle(Particle.SWEEP_ATTACK, at, 2);
                    for (LivingEntity t : near(at, 1.5)) if (done.add(t)) hit(p, t, dmg);
                }
            }
            case "dragon_katana" -> {
                p.setVelocity(dir.clone().multiply(1.8).setY(0.2));
                world.spawnParticle(Particle.FLAME, loc, 30, .3, .3, .3, .05);
                for (LivingEntity t : near(loc.clone().add(dir.clone().multiply(3)), 3)) hit(p, t, dmg);
            }
            case "shadow_blade" -> {
                effect(p, PotionEffectType.INVISIBILITY, 6, 0);
                effect(p, PotionEffectType.SPEED, 6, 1);
                world.spawnParticle(Particle.LARGE_SMOKE, loc, 40, .5, 1, .5, .01);
            }
            case "cloud_sword" -> {
                p.setVelocity(new Vector(0, 1.4, 0));
                effect(p, PotionEffectType.SLOW_FALLING, 6, 0);
                world.spawnParticle(Particle.CLOUD, loc, 40, .8, .2, .8, .05);
            }
            case "ocean_sword" -> {
                world.spawnParticle(Particle.SPLASH, loc, 200, 4, .5, 4);
                for (LivingEntity t : near(loc, 7)) {
                    if (!hit(p, t, dmg)) continue;
                    Vector pull = loc.toVector().subtract(t.getLocation().toVector());
                    if (pull.lengthSquared() > 1) t.setVelocity(pull.normalize().multiply(0.9).setY(0.3));
                }
            }
            case "mjolnir" -> {
                Block b = p.getTargetBlockExact(30);
                LivingEntity target = aimed(p, 30);
                Location at = target != null ? target.getLocation() : b != null ? b.getLocation() : null;
                if (at == null) return;
                world.strikeLightningEffect(at);
                for (LivingEntity t : near(at, 3)) hit(p, t, dmg);
            }
            case "creaking_scythe" -> {
                double heal = 0;
                for (LivingEntity t : near(loc, 4)) if (hit(p, t, dmg)) heal += 2;
                double max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                p.setHealth(Math.min(max, p.getHealth() + Math.min(heal, 8)));
                world.spawnParticle(Particle.SWEEP_ATTACK, loc.add(0, 1, 0), 12, 2, .2, 2);
            }
            case "lich_staff" -> p.launchProjectile(WitherSkull.class, dir).setYield(0); // không phá khối
            case "evoker_wand" -> {
                Vector flat = dir.clone().setY(0);
                if (flat.lengthSquared() < 0.01) return;
                flat.normalize();
                for (int i = 2; i <= 9; i++) {
                    Location at = loc.clone().add(flat.clone().multiply(i));
                    world.spawn(at, EvokerFangs.class, f -> f.setOwner(p));
                }
            }
            case "wind_staff" -> {
                world.spawnParticle(Particle.GUST, loc.clone().add(dir.clone().multiply(3)), 5, 1, 1, 1);
                for (LivingEntity t : near(loc, 6)) {
                    if (hit(p, t, dmg)) t.setVelocity(dir.clone().multiply(1.6).setY(0.6));
                }
            }
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void shoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        String id = plugin.idOf(e.getBow());
        if (id == null || e.getForce() < 0.9 && !id.endsWith("crossbow") || !ready(p, id)) return;
        if (!(e.getProjectile() instanceof AbstractArrow arrow)) return;
        arrow.getPersistentDataContainer().set(plugin.key, PersistentDataType.STRING, id);

        if (id.equals("sonic_crossbow")) {
            double dmg = plugin.weapon(id).getDouble("damage");
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 1; i <= 16; i++) {
                Location at = p.getEyeLocation().add(p.getLocation().getDirection().multiply(i));
                if (!at.getBlock().isPassable()) break;
                p.getWorld().spawnParticle(Particle.SONIC_BOOM, at, 1);
                for (LivingEntity t : near(at, 1.2)) if (done.add(t)) hit(p, t, dmg);
            }
        } else if (id.equals("artemis_bow")) {
            LivingEntity target = aimed(p, 40);
            if (target == null) return;
            int[] ticks = {0};
            arrow.getScheduler().runAtFixedRate(plugin, task -> {
                if (++ticks[0] > 60 || !target.isValid() || arrow.isInBlock()
                        || target.getWorld() != arrow.getWorld()) {
                    task.cancel();
                    return;
                }
                Vector to = target.getEyeLocation().toVector().subtract(arrow.getLocation().toVector());
                if (to.lengthSquared() > 0.1) arrow.setVelocity(to.normalize().multiply(1.6));
            }, null, 2, 1);
        }
    }

    @EventHandler
    public void land(ProjectileHitEvent e) {
        String id = e.getEntity().getPersistentDataContainer().get(plugin.key, PersistentDataType.STRING);
        if (id == null || !(e.getEntity().getShooter() instanceof Player p)) return;
        e.getEntity().getPersistentDataContainer().remove(plugin.key);
        if (id.equals("ender_bow") && p.isOnline() && p.getWorld() == e.getEntity().getWorld()) {
            Location to = e.getEntity().getLocation();
            to.setDirection(p.getLocation().getDirection());
            p.teleport(to, PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        } else if (id.equals("corrupted_crossbow") && e.getHitEntity() instanceof LivingEntity t) {
            if (!(t instanceof Player) || t.getWorld().getPVP()) effect(t, PotionEffectType.WITHER, 6, 1);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mine(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking() || mining.contains(p.getUniqueId())) return;
        if (!"war_pickaxe".equals(plugin.idOf(p.getInventory().getItemInMainHand()))) return;
        BlockFace face = p.getTargetBlockFace(6);
        if (face == null) return;
        Block center = e.getBlock();
        mining.add(p.getUniqueId());
        try {
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                Block n = face.getModY() != 0 ? center.getRelative(a, 0, b)
                        : face.getModX() != 0 ? center.getRelative(0, a, b) : center.getRelative(a, b, 0);
                if (Tag.MINEABLE_PICKAXE.isTagged(n.getType())) p.breakBlock(n);
            }
        } finally {
            mining.remove(p.getUniqueId());
        }
    }
}
