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
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

public final class EmpyreanPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey bookKey, elementKey, tierKey, livesKey, joinedKey, questKillsKey;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Random random = new Random();
    private static final List<String> ELEMENTS = List.of("FIRE", "WATER", "EARTH", "WIND", "LIGHTNING", "SHADOW", "LIGHT", "ICE", "NATURE", "BLOOD");
    private static final Map<String, String[][]> ABILITY_NAMES = Map.of(
        "FIRE", new String[][]{{"Fireball","Flame Punch","Fire Wave"},{"Flame Dash","Burning Chains","Firestorm"},{"Inferno Blast","Phoenix Dive","Magma Burst"},{"Dragon Breath","Solar Explosion","Flame Prison"},{"Phoenix Rebirth","Hellfire Rain","World Burner"},{"Divine Inferno","Sun Collapse","Eternal Phoenix"}},
        "WATER", new String[][]{{"Water Bolt","Bubble Blast","Water Push"},{"Tidal Wave","Aqua Shield","Water Spear"},{"Whirlpool","Aqua Prison","Healing Rain"},{"Tsunami","Ocean's Wrath","Tidal Prison"},{"Abyssal Dragon","Ocean Collapse","Sea King's Wrath"},{"Divine Tsunami","Primordial Ocean","World Flood"}},
        "EARTH", new String[][]{{"Rock Throw","Ground Slam","Stone Skin"},{"Earth Spike","Boulder Toss","Stone Wall"},{"Earthquake","Rock Prison","Mountain Fist"},{"Seismic Rupture","Titan's Grasp","Earth Dragon"},{"Continental Breaker","Worldquake","Mountain Collapse"},{"Divine Cataclysm","Planetary Rupture","Genesis of Stone"}},
        "WIND", new String[][]{{"Wind Gust","Air Push","Wind Blade"},{"Air Dash","Updraft","Wind Cutter"},{"Tornado","Cyclone Strike","Wind Prison"},{"Sky Breaker","Tempest","Hurricane"},{"Storm Walk","Heaven's Fury","Sky Domain"},{"Divine Cyclone","Celestial Wind","World Tornado"}},
        "LIGHTNING", new String[][]{{"Lightning Bolt","Electric Pulse","Static Shock"},{"Thunder Dash","Lightning Strike","Electric Cage"},{"Chain Lightning","Thunderstorm","Volt Explosion"},{"Storm Breaker","Thunder God's Wrath","Lightning Prison"},{"Infinite Thunder","Storm Collapse","Heaven's Judgment"},{"Divine Thunder","Absolute Lightning","World Storm"}},
        "SHADOW", new String[][]{{"Shadow Bolt","Dark Veil","Night Step"},{"Shadow Dash","Phantom Mark","Soul Drain"},{"Phantom Clone","Void Snare","Dark Burst"},{"Shadow Prison","Abyss Walk","Eclipse Strike"},{"Void Collapse","Reaper's Grasp","Eternal Night"},{"Divine Eclipse","World of Shadows","Void Sovereign"}},
        "LIGHT", new String[][]{{"Radiant Bolt","Flash Step","Minor Blessing"},{"Light Beam","Holy Shield","Healing Touch"},{"Radiant Burst","Holy Nova","Guardian Light"},{"Solar Lance","Divine Protection","Celestial Wave"},{"Judgment Ray","Seraph's Grace","Heavenly Wrath"},{"Divine Radiance","Daybreak","Celestial Judgment"}},
        "ICE", new String[][]{{"Frost Bolt","Snow Burst","Chill Step"},{"Ice Shard","Frost Wall","Frozen Touch"},{"Ice Cage","Glacier Slam","Blizzard"},{"Frost Nova","Crystal Prison","Glacial Spear"},{"Absolute Zero","Winter's Wrath","Frozen Kingdom"},{"Divine Winter","Eternal Glacier","World Freeze"}},
        "NATURE", new String[][]{{"Thorn Shot","Vine Snare","Leaf Guard"},{"Root Burst","Nature's Touch","Bramble Wall"},{"Forest's Wrath","Wild Growth","Entangling Roots"},{"Ancient Guardian","World Tree","Verdant Storm"},{"Primordial Forest","Nature's Dominion","Overgrowth"},{"Divine Bloom","Genesis Garden","World Tree's Blessing"}},
        "BLOOD", new String[][]{{"Blood Bolt","Crimson Slash","Blood Mend"},{"Blood Drain","Sanguine Dash","Crimson Mark"},{"Blood Nova","Hemorrhage","Blood Pact"},{"Crimson Storm","Blood Prison","Reaper's Cut"},{"Blood Domain","Heartseeker","Scarlet Apocalypse"},{"Divine Bloodline","World's Pulse","Eternal Crimson"}}
    );

    @Override public void onEnable() {
        saveDefaultConfig();
        bookKey = new NamespacedKey(this, "empyrean_book");
        elementKey = new NamespacedKey(this, "element");
        tierKey = new NamespacedKey(this, "tier");
        livesKey = new NamespacedKey(this, "lives");
        joinedKey = new NamespacedKey(this, "join_rolled");
        questKillsKey = new NamespacedKey(this, "quest_kills");
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("empyrean")).setExecutor(this);
        Objects.requireNonNull(getCommand("lives")).setExecutor(this);
        Objects.requireNonNull(getCommand("roll")).setExecutor(this);
        Bukkit.getScheduler().runTaskTimer(this, this::applyPassives, 20L, 20L);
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
        updateScoreboard(p);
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
        updateScoreboard(p);
    }

    private int rollTier() {
        double roll = random.nextDouble() * 100.0, edge = 0;
        String[] keys = {"common", "rare", "epic", "legendary", "mythic", "divine"};
        for (String key : keys) {
            edge += getConfig().getDouble("tier-chances." + key, 0);
            if (roll < edge) return switch (key) { case "common" -> 1; case "rare" -> 2; case "epic" -> 3; case "legendary" -> 4; case "mythic" -> 5; default -> 6; };
        }
        return 0;
    }

    private ItemStack createBook(String element, int tier) {
        ItemStack item = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + title(element) + " " + roman(tier) + " Book");
        meta.setLore(List.of(ChatColor.GRAY + "Empyrean element book", ChatColor.GRAY + "Tier: " + tier,
                ChatColor.DARK_PURPLE + "Use at an enchanting table to unlock or upgrade this element."));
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
        if (!e.getAction().isRightClick()) return;
        ItemStack held = p.getInventory().getItemInMainHand();
        if (!isBook(held)) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.ENCHANTING_TABLE) {
            e.setCancelled(true);
            ItemMeta meta = held.getItemMeta();
            int bookTier = meta.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 0);
            String bookElement = meta.getPersistentDataContainer().getOrDefault(elementKey, PersistentDataType.STRING, element(p));
            if (bookTier < tier(p) || (bookTier == tier(p) && bookElement.equals(element(p)))) {
                message(p, "That book cannot upgrade or change your current Empyrean."); return;
            }
            p.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, bookTier);
            p.getPersistentDataContainer().set(elementKey, PersistentDataType.STRING, bookElement);
            held.setAmount(held.getAmount() - 1);
            message(p, "Your Empyrean is now " + title(element(p)) + " Tier " + bookTier + ".");
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
            updateScoreboard(p);
            return;
        }
        e.setCancelled(true);
        useAbility(p, p.isSneaking() ? 2 : 1);
    }

    @EventHandler public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (isBook(p.getInventory().getItemInMainHand()) && p.isSneaking()) { e.setCancelled(true); useAbility(p, 3); }
    }

    private void useAbility(Player p, int slot) {
        int playerTier = tier(p);
        if (playerTier < 1) { message(p, "Upgrade to Tier 1 before using active abilities."); return; }
        if (!isBook(p.getInventory().getItemInMainHand())) return;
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
                    SmallFireball projectile = p.launchProjectile(SmallFireball.class);
                    projectile.setIsIncendiary(false); projectile.setYield(0); projectile.setVelocity(facing.multiply(1.35 + power * .15));
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.15 + power * .12).setY(.35));
                    p.getWorld().spawnParticle(Particle.FLAME, loc, 35 + playerTier * 8, .7, .4, .7, .03);
                } else {
                    for (Entity entity : p.getNearbyEntities(3 + playerTier, 3, 3 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(3 * power, p); target.setFireTicks(30 + playerTier * 10); }
                    p.getWorld().spawnParticle(Particle.FLAME, loc, 50 + playerTier * 12, 1.5 + playerTier * .2, 1, 1.5 + playerTier * .2, .04);
                }
            }
            case "WATER" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(2 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30 + playerTier * 10, Math.min(2, playerTier / 3))); }
                    p.getWorld().spawnParticle(Particle.SPLASH, loc, 55 + playerTier * 10, 1.5, 1, 1.5, .2);
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60 + playerTier * 15, Math.min(1, playerTier / 4)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 50 + playerTier * 12, Math.min(1, playerTier / 5)));
                    p.getWorld().spawnParticle(Particle.BUBBLE, loc, 40 + playerTier * 8, 1, 1, 1, .1);
                } else {
                    for (Entity entity : p.getNearbyEntities(5 + playerTier, 4, 5 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.setVelocity(loc.toVector().subtract(target.getLocation().toVector()).normalize().multiply(.5 + power * .2));
                    p.getWorld().spawnParticle(Particle.BUBBLE_COLUMN_UP, loc, 45 + playerTier * 8, 2, 1, 2, .1);
                }
            }
            case "EARTH" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(3 + playerTier, 3, 3 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(3.5 * power, p);
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 45 + playerTier * 10, 1.5, .4, 1.5, Material.DIRT.createBlockData());
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 70 + playerTier * 15, Math.min(2, playerTier / 3)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 0));
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 45, 1, 1, 1, Material.STONE.createBlockData());
                } else {
                    p.setVelocity(new Vector(0, .65 + playerTier * .07, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 35 + playerTier * 10, 0));
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 55 + playerTier * 8, 1, .5, 1, Material.COBBLESTONE.createBlockData());
                }
            }
            case "WIND" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(5 + playerTier, 4, 5 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.setVelocity(target.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(.8 + power * .15).setY(.35 + playerTier * .04));
                    p.getWorld().spawnParticle(Particle.GUST, loc, 12 + playerTier * 3, .8, .5, .8, .1);
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.1 + playerTier * .12).setY(.35 + playerTier * .04));
                    p.getWorld().spawnParticle(Particle.CLOUD, loc, 35 + playerTier * 8, .6, .5, .6, .08);
                } else {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 80 + playerTier * 20, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60 + playerTier * 15, Math.min(2, playerTier / 3)));
                    p.getWorld().spawnParticle(Particle.CLOUD, loc, 55 + playerTier * 8, 1, 1, 1, .1);
                }
            }
            case "LIGHTNING" -> {
                Location strike = loc.clone().add(facing.multiply(4 + playerTier));
                if (slot == 1) {
                    p.getWorld().strikeLightningEffect(strike);
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(3 * power, p);
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, strike, 30 + playerTier * 8, 1, 1, 1, .1);
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.2 + playerTier * .1).setY(.3));
                    p.getWorld().strikeLightningEffect(strike);
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, loc, 45 + playerTier * 8, 1, 1, 1, .1);
                } else {
                    for (Entity entity : p.getNearbyEntities(5 + playerTier, 4, 5 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(2.5 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30 + playerTier * 8, 0)); }
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, loc, 60 + playerTier * 10, 2, 1, 2, .15);
                }
            }
            case "SHADOW" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(2.5 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 40 + playerTier * 8, 0)); }
                    p.getWorld().spawnParticle(Particle.SOUL, loc, 45 + playerTier * 8, 1.5, 1, 1.5, .03);
                } else if (slot == 2) {
                    Location destination = loc.clone().add(facing.multiply(2.5 + playerTier * .35));
                    destination.setY(p.getLocation().getY());
                    if (destination.getBlock().isPassable() && destination.clone().add(0, 1, 0).getBlock().isPassable()) p.teleport(destination);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 25 + playerTier * 8, 0));
                    p.getWorld().spawnParticle(Particle.SMOKE, loc, 35 + playerTier * 8, .7, 1, .7, .04);
                } else {
                    for (Entity entity : p.getNearbyEntities(3 + playerTier, 3, 3 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(4 * power, p);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 30 + playerTier * 8, 0));
                    p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 55 + playerTier * 10, 1.5, 1, 1.5, .04);
                }
            }
            case "LIGHT" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(7 + playerTier, 3, 7 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.damage(2.5 * power, p);
                    p.getWorld().spawnParticle(Particle.END_ROD, loc.clone().add(facing.multiply(3)), 35 + playerTier * 8, .5, .5, .5, .04);
                } else if (slot == 2) {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof Player ally) ally.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 50 + playerTier * 12, Math.min(1, playerTier / 4)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 50 + playerTier * 12, 0));
                    p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc, 35 + playerTier * 8, 1, 1, 1, .1);
                } else {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80 + playerTier * 15, Math.min(1, playerTier / 4)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 80 + playerTier * 15, Math.min(2, playerTier / 3)));
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 50 + playerTier * 8, 1, 1, 1, .1);
                }
            }
            case "ICE" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(6 + playerTier, 3, 6 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(2 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50 + playerTier * 10, Math.min(3, playerTier / 2))); }
                    p.getWorld().spawnParticle(Particle.SNOWFLAKE, loc, 50 + playerTier * 10, 1.5, 1, 1.5, .08);
                } else if (slot == 2) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60 + playerTier * 12, 0));
                    p.getWorld().spawnParticle(Particle.BLOCK, loc, 45 + playerTier * 8, 1, 1, 1, Material.PACKED_ICE.createBlockData());
                } else {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(3 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60 + playerTier * 10, Math.min(3, playerTier / 2))); }
                    p.getWorld().spawnParticle(Particle.SNOWFLAKE, loc, 70 + playerTier * 10, 2, 1, 2, .12);
                }
            }
            case "NATURE" -> {
                if (slot == 1) {
                    for (Entity entity : p.getNearbyEntities(7 + playerTier, 3, 7 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(2.5 * power, p); target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 35 + playerTier * 8, Math.min(1, playerTier / 4))); }
                    p.getWorld().spawnParticle(Particle.CRIMSON_SPORE, loc, 45 + playerTier * 8, 1, 1, 1, .08);
                } else if (slot == 2) {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof Player ally) ally.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 50 + playerTier * 12, Math.min(1, playerTier / 4)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 50 + playerTier * 12, 0));
                    p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc, 45 + playerTier * 8, 1, 1, 1, .08);
                } else {
                    for (Entity entity : p.getNearbyEntities(5 + playerTier, 3, 5 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 45 + playerTier * 10, Math.min(2, playerTier / 3)));
                    p.getWorld().spawnParticle(Particle.COMPOSTER, loc, 60 + playerTier * 10, 1.5, 1, 1.5, .1);
                }
            }
            case "BLOOD" -> {
                if (slot == 1) {
                    LivingEntity target = null;
                    double nearest = 7 + playerTier;
                    for (Entity entity : p.getNearbyEntities(nearest, 3, nearest))
                        if (entity instanceof LivingEntity living && entity != p && living.getLocation().distanceSquared(loc) < nearest * nearest) { target = living; nearest = living.getLocation().distance(loc); }
                    if (target != null) { target.damage(3 * power, p); p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 1 + playerTier * .35)); }
                    p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, loc, 35 + playerTier * 8, 1, 1, 1, .08);
                } else if (slot == 2) {
                    p.setVelocity(facing.multiply(1.1 + playerTier * .1).setY(.25));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 35 + playerTier * 8, 0));
                    p.getWorld().spawnParticle(Particle.CRIMSON_SPORE, loc, 35 + playerTier * 8, .7, .7, .7, .05);
                } else {
                    for (Entity entity : p.getNearbyEntities(4 + playerTier, 3, 4 + playerTier))
                        if (entity instanceof LivingEntity target && entity != p) { target.damage(3 * power, p); p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + .25)); }
                    p.getWorld().spawnParticle(Particle.CRIMSON_SPORE, loc, 60 + playerTier * 10, 1.5, 1, 1.5, .1);
                }
            }
        }
        p.playSound(loc, Sound.BLOCK_BEACON_POWER_SELECT, .8f, 1.3f);
        String[][] names = ABILITY_NAMES.get(element);
        String spell = names[Math.min(5, playerTier - 1)][slot - 1];
        p.sendActionBar(net.kyori.adventure.text.Component.text(spell + " activated"));
        message(p, spell + " activated (Tier " + playerTier + ").");
    }

    @EventHandler public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        String el = element(p);
        if (el.equals("FIRE") && (e.getCause() == EntityDamageEvent.DamageCause.FIRE || e.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK || e.getCause() == EntityDamageEvent.DamageCause.LAVA))
            e.setDamage(e.getDamage() * Math.max(.25, .9 - tier(p) * .1));
        if ((el.equals("WIND") || el.equals("SHADOW")) && e.getCause() == EntityDamageEvent.DamageCause.FALL)
            e.setDamage(e.getDamage() * Math.max(.15, .8 - tier(p) * .1));
        if (el.equals("EARTH") && e.getCause() == EntityDamageEvent.DamageCause.FALL)
            e.setDamage(e.getDamage() * Math.max(.2, .85 - tier(p) * .1));
        if (el.equals("WATER") && p.isInWater()) e.setDamage(e.getDamage() * Math.max(.5, .95 - tier(p) * .05));
    }

    @EventHandler public void onCombust(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player p && element(p).equals("BLOOD") && tier(p) >= 2 && e.getDamager() instanceof LivingEntity)
            ((LivingEntity)e.getDamager()).addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 30 + tier(p) * 8, 0));
    }

    @EventHandler public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (p.getKiller() != null) {
            Player killer = p.getKiller();
            int count = killer.getPersistentDataContainer().getOrDefault(questKillsKey, PersistentDataType.INTEGER, 0);
            killer.getPersistentDataContainer().set(questKillsKey, PersistentDataType.INTEGER, count + 1);
            updateScoreboard(killer);
        }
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

    private void applyPassives() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            String el = element(p);
            int t = tier(p);
            int ticks = 45;
            if (t < 1) continue;
            switch (el) {
                case "FIRE" -> p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, ticks, 0, true, false));
                case "WATER" -> {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, ticks, Math.min(2, Math.max(0, (t - 1) / 2)), true, false));
                    if (t >= 2) p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, ticks, 0, true, false));
                }
                case "EARTH" -> p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, Math.min(1, Math.max(0, (t - 1) / 2)), true, false));
                case "WIND" -> {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, ticks, 0, true, false));
                    if (t >= 3) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, Math.min(1, (t - 3) / 2), true, false));
                }
                case "LIGHTNING" -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, Math.min(2, Math.max(0, (t - 1) / 2)), true, false));
                case "SHADOW" -> p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, ticks, 0, true, false));
                case "LIGHT" -> {
                    long time = p.getWorld().getTime();
                    if (time < 12300 && p.getLocation().getBlock().getLightFromSky() > 0)
                        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, Math.min(1, Math.max(0, (t - 1) / 3)), true, false));
                }
                case "ICE" -> p.setFreezeTicks(0);
                case "NATURE" -> {
                    Material ground = p.getLocation().subtract(0, 1, 0).getBlock().getType();
                    if (ground == Material.GRASS_BLOCK || ground == Material.MOSS_BLOCK || ground == Material.MOSS_CARPET ||
                        ground == Material.DIRT || ground == Material.ROOTED_DIRT || ground == Material.MYCELIUM ||
                        ground == Material.PODZOL || ground.name().endsWith("_LEAVES"))
                        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, Math.min(1, Math.max(0, (t - 1) / 3)), true, false));
                }
                case "BLOOD" -> {
                    double max = Objects.requireNonNull(p.getAttribute(Attribute.MAX_HEALTH)).getValue();
                    if (p.getHealth() <= max * Math.max(.25, .5 - t * .025))
                        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, Math.min(1, Math.max(0, (t - 1) / 3)), true, false));
                }
            }
        }
    }

    private void updateScoreboard(Player p) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        org.bukkit.scoreboard.Objective objective = board.registerNewObjective("empyrean", "dummy",
                net.kyori.adventure.text.Component.text("§6§lEMPYREAN"));
        objective.setDisplaySlot(org.bukkit.scoreboard.DisplaySlot.SIDEBAR);
        String[] lines = {"§7Element: §f" + title(element(p)), "§7Tier: §f" + tier(p),
                "§7Lives: §f" + lives(p), "§8ListSMP"};
        for (int i = 0; i < lines.length; i++) objective.getScore(lines[i]).setScore(lines.length - i);
        p.setScoreboard(board);
    }

    private Material questMaterial(String el) {
        return switch (el) {
            case "FIRE" -> Material.BLAZE_POWDER;
            case "WATER" -> Material.PRISMARINE_SHARD;
            case "EARTH" -> Material.AMETHYST_SHARD;
            case "WIND" -> Material.PHANTOM_MEMBRANE;
            case "LIGHTNING" -> Material.COPPER_INGOT;
            case "SHADOW" -> Material.ENDER_PEARL;
            case "LIGHT" -> Material.GLOWSTONE_DUST;
            case "ICE" -> Material.PACKED_ICE;
            case "NATURE" -> Material.MOSS_BLOCK;
            case "BLOOD" -> Material.REDSTONE;
            default -> Material.GLOWSTONE_DUST;
        };
    }

    private void showQuest(Player p) {
        Material material = questMaterial(element(p));
        int kills = p.getPersistentDataContainer().getOrDefault(questKillsKey, PersistentDataType.INTEGER, 0);
        int neededKills = getConfig().getInt("quests.player-kills-required", 10);
        int neededItems = getConfig().getInt("quests.materials-required", 64);
        int held = 0;
        for (ItemStack item : p.getInventory().getStorageContents()) if (item != null && item.getType() == material) held += item.getAmount();
        message(p, "Tier 6 quest: player kills " + kills + "/" + neededKills + "; " + material + " " + held + "/" + neededItems + ".");
        message(p, "Use /empyrean quest claim when both objectives are complete.");
    }

    private void claimQuest(Player p) {
        if (tier(p) >= 6) { message(p, "You already have Tier 6."); return; }
        String el = element(p);
        Material material = questMaterial(el);
        int neededKills = getConfig().getInt("quests.player-kills-required", 10);
        int neededItems = getConfig().getInt("quests.materials-required", 64);
        int kills = p.getPersistentDataContainer().getOrDefault(questKillsKey, PersistentDataType.INTEGER, 0);
        int held = 0;
        for (ItemStack item : p.getInventory().getStorageContents()) if (item != null && item.getType() == material) held += item.getAmount();
        if (kills < neededKills || held < neededItems) { message(p, "Quest incomplete. Use /empyrean quest to check progress."); return; }
        p.getInventory().removeItem(new ItemStack(material, neededItems));
        p.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, 6);
        p.getInventory().addItem(createBook(el, 6));
        updateScoreboard(p);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        message(p, "Tier 6 unlocked! Your Tier 6 book is quest-only and cannot upgrade anyone.");
    }

    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (lives(p) <= 0) Bukkit.getScheduler().runTask(this, () -> {
            p.setGameMode(GameMode.SPECTATOR);
            message(p, "You are eliminated. An admin can restore your lives with /lives revive.");
        });
    }

    @EventHandler public void onWindDoubleJump(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!element(p).equals("WIND") || tier(p) < 1 || !e.isFlying()) return;
        e.setCancelled(true);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setFallDistance(0);
        p.setVelocity(p.getVelocity().setY(.48 + tier(p) * .09));
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 18 + tier(p) * 5, .45, .25, .45, .04);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, .7f, 1.4f);
    }

    @EventHandler public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getFrom().getBlockX() == e.getTo().getBlockX() &&
                e.getFrom().getBlockY() == e.getTo().getBlockY() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        if (element(p).equals("WIND") && tier(p) >= 1 && p.isOnGround() && !p.isFlying()) p.setAllowFlight(true);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("roll")) {
            if (!(sender instanceof Player) && args.length == 0) { sender.sendMessage("Usage: /roll <player>"); return true; }
            Player target;
            boolean secret = args.length == 1;
            if (args.length == 0) target = (Player) sender;
            else {
                if (!sender.hasPermission("empyrean.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
                target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { sender.sendMessage("Player must be online."); return true; }
            }
            String rolledElement = ELEMENTS.get(random.nextInt(ELEMENTS.size()));
            int rolledTier = rollTier();
            target.getPersistentDataContainer().set(elementKey, PersistentDataType.STRING, rolledElement);
            target.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, rolledTier);
            target.getInventory().addItem(createBook(rolledElement, rolledTier));
            cooldowns.remove(target.getUniqueId());
            updateScoreboard(target);
            if (secret) sender.sendMessage(ChatColor.DARK_PURPLE + "Secret roll assigned to " + target.getName() + ": " + title(rolledElement) + " Tier " + rolledTier + ". No public announcement was made.");
            else message(target, "Your roll is " + title(rolledElement) + " Tier " + rolledTier + ".");
            return true;
        }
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
        if (args.length >= 1 && args[0].equalsIgnoreCase("quest")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Only players can use quests."); return true; }
            if (args.length > 1 && args[1].equalsIgnoreCase("claim")) claimQuest(p); else showQuest(p);
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(ChatColor.LIGHT_PURPLE + "ListSMP / Empyrean commands:");
            sender.sendMessage("/roll - randomly assign your element and tier");
            sender.sendMessage("/roll <player> - admin-only secret roll");
            sender.sendMessage("/listsmp give <player> <element> <tier>");
            sender.sendMessage("/listsmp giveall <player> - give all 60 books");
            sender.sendMessage("/listsmp elements | tiers | ability | stats [player] | reset <player> | reload");
            sender.sendMessage("/listsmp quest [claim] and /lives");
            return true;
        }
        if (args[0].equalsIgnoreCase("stats")) {
            Player target = args.length >= 2 && sender.hasPermission("empyrean.admin") ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
            if (target == null) { sender.sendMessage("Player not found, or you need admin permission to inspect another player."); return true; }
            sender.sendMessage(ChatColor.LIGHT_PURPLE + target.getName() + ": " + title(element(target)) + " Tier " + tier(target) + ", " + lives(target) + " lives.");
            return true;
        }
        if (args[0].equalsIgnoreCase("ability")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Only players can view their abilities."); return true; }
            int t = tier(p);
            if (t < 1) { message(p, "You do not have an active tier yet. Use /roll or upgrade with a book."); return true; }
            String[][] names = ABILITY_NAMES.get(element(p));
            String[] row = names[Math.min(5, t - 1)];
            message(p, "Tier " + t + " abilities: " + row[0] + " | " + row[1] + " | " + row[2] + ". Passive: " + passiveName(element(p)) + " (no cooldown).");
            return true;
        }
        if (args[0].equalsIgnoreCase("elements")) {
            sender.sendMessage("Elements: " + String.join(", ", ELEMENTS.stream().map(this::title).toList()));
            return true;
        }
        if (args[0].equalsIgnoreCase("tiers")) {
            sender.sendMessage("Tiers: Common (1), Rare (2), Epic (3), Legendary (4), Mythic (5), Divine (6).");
            return true;
        }
        if (!sender.hasPermission("empyrean.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig(); sender.sendMessage("Empyrean config reloaded."); return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("Player must be online."); return true; }
            target.getPersistentDataContainer().set(elementKey, PersistentDataType.STRING, "FIRE");
            target.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, 0);
            cooldowns.remove(target.getUniqueId());
            updateScoreboard(target);
            sender.sendMessage("Reset " + target.getName() + " to Fire Tier 0.");
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("giveall")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("Player must be online."); return true; }
            for (String el : ELEMENTS) for (int t = 1; t <= 6; t++) target.getInventory().addItem(createBook(el, t));
            sender.sendMessage("Gave " + target.getName() + " all 60 Empyrean books.");
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("give")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            String el = args[2].toUpperCase(Locale.ROOT);
            int t = parseInt(args[3], -1);
            if (target == null || !ELEMENTS.contains(el) || t < 1 || t > 6) {
                sender.sendMessage("Usage: /listsmp give <online-player> <fire|water|earth|wind|lightning|shadow|light|ice|nature|blood> <1-6>"); return true;
            }
            target.getInventory().addItem(createBook(el, t));
            sender.sendMessage("Gave " + target.getName() + " a " + el + " Tier " + t + " book.");
            return true;
        }
        sender.sendMessage("Usage: /listsmp give <player> <element> <tier> | giveall <player> | reset <player> | reload | help");
        return true;
    }

    private String passiveName(String el) {
        return switch (el) {
            case "FIRE" -> "Fireborn";
            case "WATER" -> "Aquatic";
            case "EARTH" -> "Unbreakable";
            case "WIND" -> "Airborne";
            case "LIGHTNING" -> "Charged";
            case "SHADOW" -> "Nightwalker";
            case "LIGHT" -> "Blessed";
            case "ICE" -> "Frostborn";
            case "NATURE" -> "Natural Growth";
            default -> "Bloodlust";
        };
    }

    private int parseInt(String value, int fallback) { try { return Integer.parseInt(value); } catch (NumberFormatException ex) { return fallback; } }
    private String title(String value) { return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1).toLowerCase(Locale.ROOT); }
    private String roman(int n) { return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> "VI"; }; }
}
