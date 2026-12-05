package com.listsmp.empyrean;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

public final class EmpyreanPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey bookKey, elementKey, tierKey, livesKey, joinedKey;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Random random = new Random();
    private static final List<String> ELEMENTS = List.of("FIRE", "WATER", "EARTH", "AIR", "DEMONIC", "DIVINE");

    @Override public void onEnable() {
        saveDefaultConfig();
        bookKey = new NamespacedKey(this, "empyrean_book");
        elementKey = new NamespacedKey(this, "element");
        tierKey = new NamespacedKey(this, "tier");
        livesKey = new NamespacedKey(this, "lives");
        joinedKey = new NamespacedKey(this, "join_rolled");
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("empyrean")).setExecutor(this);
        Objects.requireNonNull(getCommand("lives")).setExecutor(this);
        getLogger().info("Empyrean enabled.");
    }

    @Override public void onDisable() { cooldowns.clear(); }

    private String element(Player p) {
        String value = p.getPersistentDataContainer().get(elementKey, PersistentDataType.STRING);
        return value == null ? "FIRE" : value;
    }
    private int tier(Player p) {
        return p.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 0);
    }
    private int lives(Player p) {
        return p.getPersistentDataContainer().getOrDefault(livesKey, PersistentDataType.INTEGER,
                getConfig().getInt("lives.starting", 2));
    }
    private void setLives(Player p, int amount) {
        p.getPersistentDataContainer().set(livesKey, PersistentDataType.INTEGER,
                Math.max(0, Math.min(getConfig().getInt("lives.maximum", 2), amount)));
    }
    private void message(Player p, String text) { p.sendMessage(ChatColor.LIGHT_PURPLE + "[Empyrean] " + ChatColor.WHITE + text); }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.getPersistentDataContainer().has(joinedKey, PersistentDataType.BYTE)) {
            p.getPersistentDataContainer().set(joinedKey, PersistentDataType.BYTE, (byte) 1);
            p.getPersistentDataContainer().set(elementKey, PersistentDataType.STRING,
                    ELEMENTS.get(random.nextInt(ELEMENTS.size())));
            setLives(p, getConfig().getInt("lives.starting", 2));
            int rolled = rollTier();
            if (rolled > 0) p.getInventory().addItem(createBook(element(p), rolled));
            message(p, "Your element is " + title(element(p)) + ". " +
                    (rolled == 0 ? "No book was found for you this time." : "You received a Tier " + rolled + " book."));
        }
    }

    private int rollTier() {
        double roll = random.nextDouble() * 100.0, edge = 0;
        String[] keys = {"none", "tier-1", "tier-2", "tier-3", "tier-4", "tier-5"};
        for (String key : keys) {
            edge += getConfig().getDouble("join-chances." + key, 0);
            if (roll < edge) return key.equals("none") ? 0 : Integer.parseInt(key.substring(5));
        }
        return 0;
    }

    private ItemStack createBook(String element, int tier) {
        ItemStack item = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + title(element) + " " + roman(tier) + " Book");
        meta.setLore(List.of(ChatColor.GRAY + "Empyrean element book", ChatColor.GRAY + "Tier: " + tier,
                ChatColor.DARK_PURPLE + "Use to upgrade your own tier. Element does not change."));
        meta.getPersistentDataContainer().set(bookKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(elementKey, PersistentDataType.STRING, element);
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, tier);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isBook(ItemStack item) {
        return item != null && item.hasItemMeta() &&
                item.getItemMeta().getPersistentDataContainer().has(bookKey, PersistentDataType.BYTE);
    }

    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (isBook(e.getItem()) && (e.getAction().isRightClick())) {
            e.setCancelled(true);
            ItemMeta meta = e.getItem().getItemMeta();
            int bookTier = meta.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 0);
            if (bookTier >= 6) { message(p, "Tier 6 is quest-only and cannot be applied from a book."); return; }
            if (bookTier <= tier(p)) { message(p, "That book cannot upgrade your current tier."); return; }
            p.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, bookTier);
            e.getItem().setAmount(e.getItem().getAmount() - 1);
            message(p, "Your " + title(element(p)) + " progression is now Tier " + bookTier + ".");
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
            return;
        }
        if (e.getAction().isRightClick() && !p.isSneaking()) { e.setCancelled(true); useAbility(p, 1); }
        else if (e.getAction().isRightClick() && p.isSneaking()) { e.setCancelled(true); useAbility(p, 2); }
    }

    @EventHandler public void onSwap(PlayerSwapHandItemsEvent e) {
        if (e.getPlayer().isSneaking()) { e.setCancelled(true); useAbility(e.getPlayer(), 3); }
    }

    private void useAbility(Player p, int slot) {
        int playerTier = Math.max(1, tier(p));
        String element = element(p);
        String key = element + ":" + slot;
        long now = System.currentTimeMillis();
        long until = cooldowns.getOrDefault(p.getUniqueId(), Map.of()).getOrDefault(key, 0L);
        if (now < until) { message(p, "Ability cooldown: " + ((until - now + 999) / 1000) + "s."); return; }
        int seconds = getConfig().getInt("cooldowns.ability-" + slot, slot == 1 ? 8 : slot == 2 ? 18 : 35);
        cooldowns.computeIfAbsent(p.getUniqueId(), ignored -> new HashMap<>()).put(key, now + seconds * 1000L);
        double power = 1.0 + Math.max(0, playerTier - 1) * 0.22;
        Location loc = p.getLocation();
        Vector facing = loc.getDirection().normalize();

        switch (element) {
            case "FIRE" -> {
                if (slot == 1) {
                    SmallFireball fireball = p.launchProjectile(SmallFireball.class);
                    fireball.setIsIncendiary(false); fireball.setYield(0); fireball.setVelocity(facing.multiply(1.45));
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.35).setY(0.35));
                    p.getWorld().spawnParticle(Particle.FLAME, loc, 35, .7, .4, .7, .03);
                    p.getWorld().playSound(loc, Sound.ITEM_FIRECHARGE_USE, 1, 1);
                } else {
                    for (Entity entity : p.getNearbyEntities(4 * power, 3, 4 * power))
                        if (entity instanceof LivingEntity target && entity != p) {
                            target.damage(3 * power, p); target.setFireTicks(40);
                        }
                    p.getWorld().spawnParticle(Particle.FLAME, loc, 70, 2, 1, 2, .04);
                }
            }
            case "WATER" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(7, 4, 7))
                        if (entity instanceof LivingEntity target && entity != p) {
                            target.damage(2 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1));
                        }
                    p.getWorld().spawnParticle(Particle.SPLASH, loc, 65, 2, 1, 2, .2);
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0));
                    p.getWorld().spawnParticle(Particle.BUBBLE, loc, 45, 1, 1, 1, .1);
                } else {
                    for (Entity entity : p.getNearbyEntities(8, 5, 8))
                        if (entity instanceof LivingEntity target && entity != p) {
                            Vector pull = p.getLocation().toVector().subtract(target.getLocation().toVector()).normalize().multiply(.8);
                            target.setVelocity(pull);
                        }
                    p.getWorld().spawnParticle(Particle.BUBBLE_COLUMN_UP, loc, 55, 2, 1, 2, .1);
                }
            }
            case "EARTH" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(6, 3, 6))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(4 * power, p);
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 55, 1.5, .4, 1.5, Material.DIRT.createBlockData());
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 0));
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 45, 1, 1, 1, Material.STONE.createBlockData());
                } else {
                    p.setVelocity(new Vector(0, .9, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 50, 0));
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 60, 1, .5, 1, Material.COBBLESTONE.createBlockData());
                }
            }
            case "AIR" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(8, 4, 8))
                        if (entity instanceof LivingEntity target && entity != p)
                            target.setVelocity(target.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(1.2).setY(.45));
                    p.getWorld().spawnParticle(Particle.GUST, loc, 12, .8, .5, .8, .1);
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.6).setY(.45));
                    p.getWorld().spawnParticle(Particle.CLOUD, loc, 45, .6, .5, .6, .08);
                } else {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 160, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 1));
                    p.getWorld().spawnParticle(Particle.CLOUD, loc, 65, 1, 1, 1, .1);
                }
            }
            case "DEMONIC" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(9, 4, 9))
                        if (entity instanceof LivingEntity target && entity != p) {
                            target.damage(4 * power, p); p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 50, 0));
                        }
                    p.getWorld().spawnParticle(Particle.SOUL, loc, 55, 1.5, 1, 1.5, .03);
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 50, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 1));
                    p.getWorld().spawnParticle(Particle.SMOKE, loc, 40, .7, 1, .7, .04);
                } else {
                    for (Entity entity : p.getNearbyEntities(5, 3, 5))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(6 * power, p);
                    p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 75, 2, 1, 2, .04);
                }
            }
            default -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(8, 4, 8))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(4 * power, p);
                    p.getWorld().spawnParticle(Particle.END_ROD, loc, 55, 1, 1, 1, .08);
                } else if (slot == 2) {
                    for (Entity entity : p.getNearbyEntities(6, 3, 6))
                        if (entity instanceof Player target) target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0));
                    p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc, 40, 1, 1, 1, .1);
                } else {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 1));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1));
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 65, 1, 1, 1, .1);
                }
            }
        }
        p.playSound(loc, Sound.BLOCK_BEACON_POWER_SELECT, .8f, 1.3f);
        message(p, title(element) + " ability " + slot + " activated (Tier " + playerTier + ").");
    }

    @EventHandler public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        String el = element(p);
        if (el.equals("FIRE") && e.getCause() == EntityDamageEvent.DamageCause.FIRE ||
            el.equals("FIRE") && e.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK ||
            el.equals("FIRE") && e.getCause() == EntityDamageEvent.DamageCause.LAVA) e.setDamage(e.getDamage() * .65);
        if (el.equals("AIR") && e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * .45);
        if (el.equals("EARTH") && tier(p) >= 3 && e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * .5);
        if (el.equals("WATER") && p.isInWater()) e.setDamage(e.getDamage() * .9);
    }

    @EventHandler public void onCombust(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player p && element(p).equals("DEMONIC") && tier(p) >= 2 && e.getDamager() instanceof LivingEntity)
            ((LivingEntity)e.getDamager()).addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 40, 0));
    }

    @EventHandler public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        int remaining = Math.max(0, lives(p) - 1);
        setLives(p, remaining);
        e.setDeathMessage(e.getDeathMessage() + ChatColor.GRAY + " [" + remaining + " lives left]");
        if (remaining == 0) {
            Iterator<ItemStack> it = e.getDrops().iterator();
            while (it.hasNext()) {
                ItemStack item = it.next();
                if (isBook(item)) it.remove();
            }
            for (ItemStack item : p.getInventory().getContents()) if (isBook(item)) {
                e.getDrops().add(item.clone());
                p.getInventory().remove(item);
            }
            message(p, "You have been eliminated. Your Empyrean book has dropped.");
        }
    }

    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (lives(p) <= 0) Bukkit.getScheduler().runTask(this, () -> {
            p.setGameMode(GameMode.SPECTATOR);
            message(p, "You are eliminated. An admin can restore your lives with /lives revive.");
        });
    }

    @EventHandler public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getFrom().getBlockX() == e.getTo().getBlockX() &&
                e.getFrom().getBlockY() == e.getTo().getBlockY() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        if (element(p).equals("WATER") && p.isInWater()) p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 60, 0, true, false));
        if (element(p).equals("AIR") && tier(p) >= 2) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false));
        if (element(p).equals("DIVINE")) p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 40, 0, true, false));
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("lives")) {
            if (args.length == 0 && sender instanceof Player p) { message(p, "Lives: " + lives(p) + "/" + getConfig().getInt("lives.maximum", 2)); return true; }
            if (!sender.hasPermission("empyrean.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            if (args.length == 2 && args[0].equalsIgnoreCase("check")) {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target != null) sender.sendMessage(target.getName() + " has " + lives(target) + " lives."); else sender.sendMessage("Player must be online.");
                return true;
            }
            if ((args.length == 3 && args[0].equalsIgnoreCase("set")) || (args.length == 2 && args[0].equalsIgnoreCase("revive"))) {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { sender.sendMessage("Player must be online."); return true; }
                int amount = args[0].equalsIgnoreCase("revive") ? getConfig().getInt("lives.starting", 2) : parseInt(args[2], -1);
                if (amount < 0) { sender.sendMessage("Invalid lives amount."); return true; }
                setLives(target, amount);
                if (amount > 0 && target.getGameMode() == GameMode.SPECTATOR) target.setGameMode(GameMode.SURVIVAL);
                sender.sendMessage("Updated " + target.getName() + "'s lives to " + lives(target) + ".");
                return true;
            }
            sender.sendMessage("Usage: /lives [check <player>|set <player> <amount>|revive <player>]");
            return true;
        }
        if (!sender.hasPermission("empyrean.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig(); sender.sendMessage("Empyrean config reloaded."); return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("give")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            String el = args[2].toUpperCase(Locale.ROOT);
            int t = parseInt(args[3], -1);
            if (target == null || !ELEMENTS.contains(el) || t < 1 || t > 6) {
                sender.sendMessage("Usage: /empyrean give <online-player> <fire|water|earth|air|demonic|divine> <1-6>"); return true;
            }
            target.getInventory().addItem(createBook(el, t));
            sender.sendMessage("Gave " + target.getName() + " a " + el + " Tier " + t + " book.");
            return true;
        }
        sender.sendMessage("Usage: /empyrean give <player> <element> <tier> | /empyrean reload");
        return true;
    }

    private int parseInt(String value, int fallback) { try { return Integer.parseInt(value); } catch (NumberFormatException ex) { return fallback; } }
    private String title(String value) { return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1).toLowerCase(Locale.ROOT); }
    private String roman(int n) { return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> "VI"; }; }
}
