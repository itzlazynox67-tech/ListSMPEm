package com.listsmp.pvp;

import org.bukkit.NamespacedKey;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.*;
import org.bukkit.util.Vector;
import org.bukkit.util.StringUtil;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class PvpLivesPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private final Map<UUID, Integer> lives = new HashMap<>();
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> bowCharged = new ConcurrentHashMap<>();
    private final Map<String, Integer> doomcleaverCombos = new ConcurrentHashMap<>();
    private final Map<String, Long> doomcleaverLastHit = new ConcurrentHashMap<>();
    private final Map<UUID, Double> doomcleaverStoredDamage = new ConcurrentHashMap<>();
    private final Map<UUID, Long> doomcleaverDamageWindowEnd = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> voidbreakerSlashCharges = new ConcurrentHashMap<>();
    private final Set<UUID> voidbreakerSlashDamage = ConcurrentHashMap.newKeySet();
    private final Set<UUID> tempestDashPending = ConcurrentHashMap.newKeySet();
    private final Set<UUID> tempestDoubleJumpUsed = ConcurrentHashMap.newKeySet();
    private final Set<UUID> tempestFlightGranted = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Location> frozenPlayers = new ConcurrentHashMap<>();
    private boolean lifeDisplayEnabled = true;
    private boolean livesSystemEnabled = true;
    private int startingLives = 2;
    private boolean deathSoundEnabled = true;
    private float deathSoundVolume = 1.0f;
    private float deathSoundPitch = 1.0f;
    private int doomcleaverWindowSeconds = 5;
    private int doomcleaverCooldownSeconds = 120;
    private boolean tempestFallDamageEnabled = true;
    private double tempestDoubleJumpForward = 1.00;
    private NamespacedKey dashMaceKey;
    private NamespacedKey customMenuItemKey;
    private static final String LISTSMP_MENU_TITLE = ChatColor.DARK_PURPLE + "ListSMP";
    private static final String WEAPON_MENU_TITLE = ChatColor.DARK_PURPLE + "ListSMP Weapons";
    private File livesFile;
    private org.bukkit.configuration.file.YamlConfiguration livesData;

    @Override public void onEnable() {
        saveDefaultConfig();
        lifeDisplayEnabled = getConfig().getBoolean("life-display-enabled", true);
        livesSystemEnabled = getConfig().getBoolean("lives-system-enabled", true);
        startingLives = Math.max(1, Math.min(2, getConfig().getInt("starting-lives", 2)));
        deathSoundEnabled = getConfig().getBoolean("death-sound.enabled", true);
        deathSoundVolume = (float) Math.max(0.0, Math.min(4.0, getConfig().getDouble("death-sound.volume", 1.0)));
        deathSoundPitch = (float) Math.max(0.5, Math.min(2.0, getConfig().getDouble("death-sound.pitch", 1.0)));
        doomcleaverWindowSeconds = Math.max(1, getConfig().getInt("abilities.doomcleaver.damage-window-seconds", 5));
        doomcleaverCooldownSeconds = Math.max(1, getConfig().getInt("abilities.doomcleaver.cooldown-seconds", 120));
        tempestFallDamageEnabled = getConfig().getBoolean("abilities.tempest.fall-damage-immunity", true);
        tempestDoubleJumpForward = Math.max(0.0, Math.min(3.0,
                getConfig().getDouble("abilities.tempest.double-jump-forward", 1.00)));
        dashMaceKey = new NamespacedKey(this, "dash_mace");
        customMenuItemKey = new NamespacedKey(this, "listsmp_custom_item");
        livesFile = new File(getDataFolder(), "lives.yml");
        livesData = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(livesFile);
        for (String id : livesData.getKeys(false)) {
            try { lives.put(UUID.fromString(id), Math.max(0, Math.min(2, livesData.getInt(id, 2)))); }
            catch (IllegalArgumentException ignored) {}
        }
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("pvpitems")).setExecutor(this);
        Objects.requireNonNull(getCommand("pvpitems")).setTabCompleter(this);
        Objects.requireNonNull(getCommand("listsmp")).setExecutor(this);
        Objects.requireNonNull(getCommand("listsmp")).setTabCompleter(this);
        refreshLifeHearts();
        // Tempest grants one mid-air jump while the mace is anywhere in the inventory.
        new BukkitRunnable() {
            @Override public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    UUID id = player.getUniqueId();
                    if (player.getGameMode() == GameMode.CREATIVE
                            || player.getGameMode() == GameMode.SPECTATOR
                            || !hasTempestAnywhere(player)) {
                        tempestDoubleJumpUsed.remove(id);
                        if (tempestFlightGranted.remove(id)) player.setAllowFlight(false);
                        continue;
                    }
                    if (player.isOnGround()) {
                        tempestDoubleJumpUsed.remove(id);
                        if (tempestFlightGranted.remove(id)) player.setAllowFlight(false);
                    } else if (!tempestDoubleJumpUsed.contains(id) && !player.getAllowFlight()) {
                        player.setAllowFlight(true);
                        tempestFlightGranted.add(id);
                    }
                }
            }
        }.runTaskTimer(this, 1L, 1L);
        new BukkitRunnable() {
            @Override public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (lifeDisplayEnabled) updateLifeHearts(p);
                }
            }
        }.runTaskTimer(this, 1L, 20L);
        getLogger().info("PvP Lives enabled.");
    }

    @Override public void onDisable() { saveLives(); }

    private void saveLives() {
        for (Map.Entry<UUID, Integer> e : lives.entrySet()) livesData.set(e.getKey().toString(), e.getValue());
        try { livesData.save(livesFile); } catch (IOException ex) { getLogger().severe("Could not save lives: " + ex.getMessage()); }
    }

    private int lives(Player p) { return lives.computeIfAbsent(p.getUniqueId(), id -> startingLives); }

    private void setLives(Player target, int amount) {
        int value = Math.max(0, Math.min(2, amount));
        lives.put(target.getUniqueId(), value);
        if (livesSystemEnabled) {
            if (value == 0) target.setGameMode(GameMode.SPECTATOR);
            else if (target.getGameMode() == GameMode.SPECTATOR) target.setGameMode(GameMode.SURVIVAL);
        }
        saveLives();
        if (lifeDisplayEnabled) updateLifeHearts(target);
    }

    private int randomLives() { return 1 + new Random().nextInt(2); }

    private boolean isNpc(Entity entity) {
        return entity.hasMetadata("NPC") && entity instanceof LivingEntity;
    }

    private int randomizeNpcs(Collection<World> worlds) {
        int count = 0;
        for (World world : worlds) {
            for (Entity entity : world.getEntities()) {
                if (!isNpc(entity)) continue;
                lives.put(entity.getUniqueId(), randomLives());
                count++;
            }
        }
        saveLives();
        return count;
    }
    @EventHandler public void onLivesCommand(PlayerCommandPreprocessEvent e) {
        String[] parts = e.getMessage().trim().split("\\s+");
        if (parts.length != 3 || !parts[0].equalsIgnoreCase("/list")
                || !parts[1].equalsIgnoreCase("lives") || !parts[2].equalsIgnoreCase("toggle")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        lifeDisplayEnabled = !lifeDisplayEnabled;
        getConfig().set("life-display-enabled", lifeDisplayEnabled);
        saveConfig();
        refreshLifeHearts();
        Bukkit.broadcastMessage(ChatColor.GOLD + "Global nametag hearts turned "
                + (lifeDisplayEnabled ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF")
                + ChatColor.GOLD + " by " + p.getName() + ".");
    }

    private void showLives(Player p) {
        updateLifeHearts(p);
    }

    private String lifeTeamName(Player player) {
        return "lv" + player.getUniqueId().toString().replace("-", "").substring(0, 14);
    }

    private void updateLifeHearts(Player p) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = lifeTeamName(p);
        Team team = board.getTeam(teamName);
        if (!lifeDisplayEnabled) {
            if (team != null) team.unregister();
            return;
        }
        if (team == null) team = board.registerNewTeam(teamName);
        team.setPrefix(ChatColor.WHITE + "❤ ".repeat(Math.max(0, Math.min(2, lives(p)))));
        if (!team.hasEntry(p.getName())) team.addEntry(p.getName());
    }

    private void refreshLifeHearts() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective objective = board.getObjective("pvplives");
        if (objective != null) objective.unregister();
        for (Player online : Bukkit.getOnlinePlayers()) updateLifeHearts(online);
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        lives(p);
        saveLives();
        if (livesSystemEnabled && lives(p) <= 0) {
            if (p.isOp()) p.setGameMode(GameMode.SPECTATOR);
            else Bukkit.getScheduler().runTask(this, () -> {
                if (p.isOnline()) p.kickPlayer(ChatColor.RED + "You have been eliminated.");
            });
        }
        if (lifeDisplayEnabled) updateLifeHearts(p);
    }

    @EventHandler public void onDeath(PlayerDeathEvent e) {
        if (!livesSystemEnabled) return;
        Player p = e.getEntity();
        lives.put(p.getUniqueId(), Math.max(0, lives(p) - 1));
        saveLives();
        Bukkit.getScheduler().runTask(this, this::refreshLifeHearts);
        if (lives(p) == 0) {
            e.setDeathMessage(null);
            if (deathSoundEnabled) {
                // Play at each online player so everyone hears it regardless of distance or world.
                for (Player listener : Bukkit.getOnlinePlayers()) {
                    listener.playSound(listener.getLocation(), Sound.ENTITY_WITHER_DEATH,
                            deathSoundVolume, deathSoundPitch);
                }
            }
            p.sendMessage(ChatColor.RED + "You have been eliminated.");
            if (p.isOp()) {
                Bukkit.broadcastMessage(ChatColor.YELLOW + p.getName() + " left the game");
                Bukkit.getScheduler().runTask(this, () -> {
                    if (p.isOnline()) p.setGameMode(GameMode.SPECTATOR);
                });
            } else {
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (p.isOnline()) p.kickPlayer(ChatColor.RED + "You have been eliminated.");
                }, 1L);
            }
        } else {
            p.sendMessage(ChatColor.GOLD + "You lost a life.");
        }
    }

    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!livesSystemEnabled) return;
        if (lives(p) <= 0 && p.isOp()) Bukkit.getScheduler().runTask(this, () -> p.setGameMode(GameMode.SPECTATOR));
        else Bukkit.getScheduler().runTaskLater(this, () -> {
            if (lifeDisplayEnabled) updateLifeHearts(p);
        }, 2L);
    }

    private ItemStack menuItem(Material material, String name, String ability, String details) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "✦ " + ChatColor.GOLD + name + ChatColor.LIGHT_PURPLE + " ✦");
        meta.getPersistentDataContainer().set(customMenuItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.setLore(List.of(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━",
                ChatColor.AQUA + "✧ " + ChatColor.WHITE + ability,
                ChatColor.GRAY + details,
                ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━"));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createDashMace() {
        ItemStack mace = new ItemStack(Material.MACE);
        ItemMeta meta = mace.getItemMeta();
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.DENSITY, 5, true);
        meta.addEnchant(Enchantment.WIND_BURST, 3, true);
        meta.getPersistentDataContainer().set(dashMaceKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(customMenuItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "✦ " + ChatColor.GOLD + "TEMPEST" + ChatColor.LIGHT_PURPLE + " ✦");
        meta.setLore(List.of(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━",
                ChatColor.AQUA + "✧ Ability: " + ChatColor.WHITE + "Sky Dash",
                ChatColor.GRAY + "Enchantments: " + ChatColor.YELLOW + "Density V, Wind Burst III",
                ChatColor.GRAY + "Cooldown: " + ChatColor.YELLOW + "10 seconds (resets on a successful smash; a miss starts the cooldown)",
                ChatColor.GRAY + "Unbreakable",
                ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━"));
        meta.setItemModel(new NamespacedKey("listsmp", "tempest"));
        mace.setItemMeta(meta);
        return mace;
    }

    private void applyMaxEnchants(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        // Every weapon distributed by the custom-item menu is unbreakable.
        meta.setUnbreakable(true);
        switch (item.getType()) {
            case DIAMOND_SWORD, NETHERITE_SWORD -> {
                meta.addEnchant(Enchantment.SHARPNESS, 5, true);
                meta.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
                meta.addEnchant(Enchantment.LOOTING, 3, true);
                meta.addEnchant(Enchantment.SWEEPING_EDGE, 3, true);
                meta.addEnchant(Enchantment.KNOCKBACK, 1, true);
            }
            case DIAMOND_AXE, NETHERITE_AXE -> {
                meta.addEnchant(Enchantment.SHARPNESS, 20, true);
                meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
                meta.addEnchant(Enchantment.SWEEPING_EDGE, 3, true);
                meta.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
                meta.addEnchant(Enchantment.LOOTING, 3, true);
                meta.addEnchant(Enchantment.KNOCKBACK, 1, true);
                // Match netherite sword swing speed while retaining native axe hit damage
                // and vanilla shield disabling.
                meta.addAttributeModifier(org.bukkit.attribute.Attribute.ATTACK_SPEED,
                        new org.bukkit.attribute.AttributeModifier(
                                new NamespacedKey(this, "doomcleaver_sword_speed"),
                                0.7,
                                org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER,
                                org.bukkit.inventory.EquipmentSlotGroup.MAINHAND));
            }
            case NETHERITE_SPEAR -> {
                meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            }
            case TRIDENT -> {
                meta.addEnchant(Enchantment.RIPTIDE, 3, true);
                meta.addEnchant(Enchantment.IMPALING, 5, true);
            }
            case BOW -> {
                meta.addEnchant(Enchantment.POWER, 5, true);
                meta.addEnchant(Enchantment.PUNCH, 2, true);
                meta.addEnchant(Enchantment.FLAME, 1, true);
                meta.addEnchant(Enchantment.INFINITY, 1, true);
            }
            case CROSSBOW -> {
                meta.addEnchant(Enchantment.QUICK_CHARGE, 3, true);
                meta.addEnchant(Enchantment.MULTISHOT, 1, true);
                meta.addEnchant(Enchantment.INFINITY, 1, true);
            }
            case SHIELD -> {
            }
            default -> { }
        }
        item.setItemMeta(meta);
    }

    private void openListSmpMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, LISTSMP_MENU_TITLE);
        ItemStack items = new ItemStack(Material.CHEST);
        ItemMeta itemsMeta = items.getItemMeta();
        itemsMeta.setDisplayName(ChatColor.GOLD + "Items");
        itemsMeta.setLore(List.of(ChatColor.GRAY + "Open the special weapon menu."));
        items.setItemMeta(itemsMeta);
        menu.setItem(11, items);

        ItemStack livesItem = new ItemStack(Material.RED_DYE);
        ItemMeta livesMeta = livesItem.getItemMeta();
        livesMeta.setDisplayName(ChatColor.RED + "Lives");
        livesMeta.setLore(List.of(ChatColor.GRAY + "Your remaining lives are shown as hearts below your name."));
        livesItem.setItemMeta(livesMeta);
        menu.setItem(15, livesItem);
        player.openInventory(menu);
    }

    @EventHandler public void onListSmpMenuClick(InventoryClickEvent e) {
        if (!LISTSMP_MENU_TITLE.equals(e.getView().getTitle())) return;
        e.setCancelled(true);
        if (e.getRawSlot() < 0 || e.getRawSlot() >= e.getView().getTopInventory().getSize()) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        if (clicked.getType() == Material.CHEST) {
            openWeaponMenu(player);
        } else if (clicked.getType() == Material.RED_DYE) {
            player.sendMessage(ChatColor.GOLD + "Your lives: " + ChatColor.RED + "❤".repeat(Math.max(0, lives(player))));
            player.closeInventory();
        }
    }

    private void openWeaponMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, WEAPON_MENU_TITLE);
        menu.setItem(10, menuItem(Material.NETHERITE_SWORD, "VOIDBREAKER",
                "CLEAN SLICE / VOID PULL", "Right-click: 7-heart clean slice (80s cooldown)  •  Sneak + right-click: pulls players and visibly draws up to 1,000 blocks into a dark orb; traps players for 20 seconds in a 40-block radius (2-minute cooldown)"));
        menu.setItem(11, menuItem(Material.NETHERITE_AXE, "DOOMCLEAVER",
                "DAMAGE RETURN", "Right-click to store all damage taken for 5 seconds; your next hit returns the total  •  2-minute cooldown"));
        menu.setItem(12, createDashMace());
        menu.setItem(13, menuItem(Material.TRIDENT, "TIDEBREAKER",
                "WATER TORNADO", "Pulls nearby targets into a floating water tornado  •  18s cooldown"));
        menu.setItem(14, menuItem(Material.BOW, "DRAGONFIRE BOW",
                "EXPLOSIVE SHOT", "Explosive arrow impact  •  No cooldown"));
        menu.setItem(15, menuItem(Material.CROSSBOW, "STORMLOADER",
                "RAPID FIRE", "Harming I arrows during rapid fire  •  60s cooldown"));
        menu.setItem(16, menuItem(Material.SHIELD, "BULWARK",
                "LAST STAND", "Temporary invulnerability  •  3-minute cooldown"));
        menu.setItem(17, menuItem(Material.NETHERITE_SPEAR, "SKYPIERCER",
                "HARPOON", "Sneak + right-click to throw and reel a hit player toward you  •  20s cooldown"));
        player.openInventory(menu);
    }

    @EventHandler public void onWeaponMenuClick(InventoryClickEvent e) {
        if (!WEAPON_MENU_TITLE.equals(e.getView().getTitle())) return;
        e.setCancelled(true);
        if (e.getRawSlot() < 0 || e.getRawSlot() >= e.getView().getTopInventory().getSize()) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        ItemStack reward;
        switch (clicked.getType()) {
            case NETHERITE_SWORD -> reward = new ItemStack(Material.NETHERITE_SWORD);
            case NETHERITE_AXE -> reward = new ItemStack(Material.NETHERITE_AXE);
            case MACE -> reward = createDashMace();
            case TRIDENT -> reward = new ItemStack(Material.TRIDENT);
            case NETHERITE_SPEAR -> reward = new ItemStack(Material.NETHERITE_SPEAR);
            case BOW -> reward = new ItemStack(Material.BOW);
            case CROSSBOW -> reward = new ItemStack(Material.CROSSBOW);
            case SHIELD -> reward = new ItemStack(Material.SHIELD);
            default -> { return; }
        }
        applyMaxEnchants(reward);
        ItemMeta rewardMeta = reward.getItemMeta();
        rewardMeta.getPersistentDataContainer().set(customMenuItemKey, PersistentDataType.BYTE, (byte) 1);
        if (clicked.getType() != Material.MACE) {
            ItemMeta menuMeta = clicked.getItemMeta();
            if (menuMeta != null && menuMeta.hasDisplayName()) rewardMeta.setDisplayName(menuMeta.getDisplayName());
            if (menuMeta != null && menuMeta.hasLore()) rewardMeta.setLore(menuMeta.getLore());
            reward.setItemMeta(rewardMeta);
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(reward);
        for (ItemStack item : leftover.values()) player.getWorld().dropItemNaturally(player.getLocation(), item);
        player.sendMessage(ChatColor.GREEN + "Claimed " + clicked.getItemMeta().getDisplayName() + ChatColor.GREEN + "!");
        player.closeInventory();
    }

    private boolean isCustomWeapon(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer()
                .has(customMenuItemKey, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onTempestDoubleJump(PlayerToggleFlightEvent e) {
        Player player = e.getPlayer();
        UUID id = player.getUniqueId();

        // Never interfere with legitimate creative/spectator flight.
        if (player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) return;

        // Any flight toggle outside the one permitted TEMPEST air-jump is blocked.
        if (!hasTempestAnywhere(player) || player.isOnGround()
                || tempestDoubleJumpUsed.contains(id) || !tempestFlightGranted.contains(id)) {
            e.setCancelled(true);
            player.setFlying(false);
            player.setAllowFlight(false);
            tempestFlightGranted.remove(id);
            return;
        }

        e.setCancelled(true);
        player.setFlying(false);
        player.setAllowFlight(false);
        tempestFlightGranted.remove(id);
        tempestDoubleJumpUsed.add(id);
        // Bliss-style puff: a quick forward-and-upward air burst, rather than
        // a second vertical jump. Keep some of the player's existing momentum.
        Vector look = player.getEyeLocation().getDirection().setY(0);
        if (look.lengthSquared() < 0.0001) {
            look = player.getVelocity().clone().setY(0);
        }
        if (look.lengthSquared() < 0.0001) look = new Vector(0, 0, 1);
        look.normalize();

        Vector velocity = player.getVelocity().multiply(0.25);
        velocity.setX(velocity.getX() + look.getX() * tempestDoubleJumpForward);
        velocity.setZ(velocity.getZ() + look.getZ() * tempestDoubleJumpForward);
        velocity.setY(0.58);
        player.setVelocity(velocity);
        player.setFallDistance(0);
        Location puff = player.getLocation().add(0, 0.45, 0);
        player.getWorld().playSound(puff, Sound.ENTITY_BREEZE_JUMP, 1.0f, 1.8f);
        player.getWorld().spawnParticle(Particle.CLOUD, puff, 28, .42, .22, .42, .12);
        player.getWorld().spawnParticle(Particle.CLOUD,
                puff.clone().add(look.clone().multiply(-0.65)), 16, .28, .18, .28, .08);
        player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,
                puff.clone().add(0, .25, 0), 10, .25, .3, .25, .06);
        player.sendActionBar(ChatColor.AQUA + "TEMPEST: Puff!");
    }

    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if (!e.getAction().isRightClick()) return;
        Player p = e.getPlayer();
        if (e.getHand() == EquipmentSlot.OFF_HAND) return;
        ItemStack item = p.getInventory().getItemInMainHand();

        // Only ListSMP-issued weapons may trigger plugin abilities. Vanilla items
        // are left completely untouched, including their normal right-click behavior.
        if (!isCustomWeapon(item)) return;
        Material type = item.getType();

        if (type == Material.SHIELD) {
            if (p.isSneaking() && hasWeaponName(item, "BULWARK")) {
                e.setCancelled(true);
                activateShield(p);
            }
            return;
        }
        switch (type) {
            case DIAMOND_SWORD, NETHERITE_SWORD, IRON_SWORD, GOLDEN_SWORD, STONE_SWORD, WOODEN_SWORD -> {
                if (hasWeaponName(item, "VOIDBREAKER")) {
                    e.setCancelled(true);
                    if (p.isSneaking()) fireVoidbreakerSlice(p, false);
                    else fireVoidbreakerSlice(p, true);
                }
            }
            case NETHERITE_AXE -> {
                if (hasWeaponName(item, "DOOMCLEAVER")) activateDoomcleaver(p);
            }
            case MACE -> skyDash(p, item);
            case TRIDENT -> {
                if (p.isSneaking()) {
                    e.setCancelled(true);
                    tidalCrash(p);
                }
            }
            case NETHERITE_SPEAR -> {
                if (p.isSneaking() && hasWeaponName(item, "SKYPIERCER")) {
                    e.setCancelled(true);
                    throwHarpoon(p);
                }
            }
            case BOW -> {
                bowCharged.put(p.getUniqueId(), System.currentTimeMillis() + 8000);
                p.sendMessage(ChatColor.GOLD + "✦ DRAGONFIRE: " + ChatColor.RED + "EXPLOSIVE SHOT ARMED");
            }
            case CROSSBOW -> {
                if (hasWeaponName(item, "STORMLOADER")) beginStormloaderCharge(p);
            }
            default -> {}
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVoidbreakerCriticalHarvest(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)
                || !(e.getEntity() instanceof Player)) return;

        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.getType() != Material.NETHERITE_SWORD
                || !isCustomWeapon(weapon) || !hasWeaponName(weapon, "VOIDBREAKER")) return;
        if (voidbreakerSlashDamage.contains(attacker.getUniqueId())) return;

        // A vanilla-style critical hit: the player is falling, fully charged,
        // and not sprinting, climbing, swimming, blinded, or riding.
        if (attacker.isOnGround() || attacker.getFallDistance() <= 0.0f
                || attacker.isSprinting() || attacker.isClimbing() || attacker.isInWater()
                || attacker.isInsideVehicle()
                || attacker.hasPotionEffect(PotionEffectType.BLINDNESS)
                || attacker.getAttackCooldown() < 0.9f) return;

        if (ThreadLocalRandom.current().nextDouble() < 0.25) {
            double maxHealth = Objects.requireNonNull(attacker.getAttribute(
                    org.bukkit.attribute.Attribute.MAX_HEALTH)).getValue();
            attacker.setHealth(Math.min(maxHealth, attacker.getHealth() + 4.0));
            attacker.sendActionBar(ChatColor.LIGHT_PURPLE + "VOIDBREAKER: "
                    + ChatColor.WHITE + "Critical Harvest +2 hearts");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTempestSmashHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)
                || !(e.getEntity() instanceof Player)
                || !DamageType.MACE_SMASH.equals(e.getDamageSource().getDamageType())) return;
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.getType() != Material.MACE || !isCustomWeapon(weapon)
                || !hasWeaponName(weapon, "TEMPEST")) return;

        // A successful smash during the current dash chain refunds the dash cooldown.
        if (tempestDashPending.remove(attacker.getUniqueId())) {
            cooldowns.remove(attacker.getUniqueId() + ":tempest-sky-dash");
            attacker.sendActionBar(ChatColor.AQUA + "TEMPEST smash connected — Sky Dash reset!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTempestFallDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!tempestFallDamageEnabled || !hasTempestAnywhere(player)) return;

        e.setCancelled(true);
        player.setFallDistance(0.0f);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDoomcleaverDamageTaken(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        UUID id = player.getUniqueId();
        long until = doomcleaverDamageWindowEnd.getOrDefault(id, 0L);
        long now = System.currentTimeMillis();
        if (until <= now) {
            doomcleaverDamageWindowEnd.remove(id);
            doomcleaverStoredDamage.remove(id);
            return;
        }
        double damage = e.getFinalDamage();
        if (damage > 0.0) {
            double total = doomcleaverStoredDamage.merge(id, damage, Double::sum);
            player.sendActionBar(ChatColor.RED + "DOOMCLEAVER stored: "
                    + String.format(Locale.US, "%.2f", total) + " damage");
        }
    }

    private void activateDoomcleaver(Player player) {
        if (!ready(player, "doomcleaver-damage-return", doomcleaverCooldownSeconds)) return;
        UUID id = player.getUniqueId();
        doomcleaverStoredDamage.put(id, 0.0);
        doomcleaverDamageWindowEnd.put(id, System.currentTimeMillis() + doomcleaverWindowSeconds * 1000L);
        player.sendMessage(ChatColor.DARK_PURPLE + "✦ DOOMCLEAVER: "
                + ChatColor.RED + "DAMAGE RETURN ACTIVE — take damage, then strike within 5 seconds!");
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, .8f, .75f);
        player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0),
                24, .45, .65, .45, .12);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (doomcleaverDamageWindowEnd.getOrDefault(id, 0L) <= System.currentTimeMillis()) {
                doomcleaverDamageWindowEnd.remove(id);
                doomcleaverStoredDamage.remove(id);
                if (player.isOnline()) player.sendActionBar(ChatColor.GRAY + "DOOMCLEAVER: Damage window ended.");
            }
        }, doomcleaverWindowSeconds * 20L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDoomcleaverHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)
                || !(e.getEntity() instanceof Player target)) return;
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.getType() != Material.NETHERITE_AXE
                || !isCustomWeapon(weapon) || !hasWeaponName(weapon, "DOOMCLEAVER")) return;

        UUID attackerId = attacker.getUniqueId();
        long damageWindowEnd = doomcleaverDamageWindowEnd.getOrDefault(attackerId, 0L);
        if (damageWindowEnd > System.currentTimeMillis()) {
            double storedDamage = doomcleaverStoredDamage.getOrDefault(attackerId, 0.0);
            if (storedDamage > 0.0) {
                // Consume before applying bonus damage so the reflected hit cannot trigger itself.
                doomcleaverDamageWindowEnd.remove(attackerId);
                doomcleaverStoredDamage.remove(attackerId);

                // Apply one tick later: applying damage inside the original hit event can be
                // rejected by Minecraft's same-tick invulnerability frames.
                Bukkit.getScheduler().runTask(this, () -> {
                    if (!target.isOnline() || target.isDead() || !attacker.isOnline()) return;
                    // Clear both invulnerability timing values so the reflected hit is not swallowed.
                    target.setNoDamageTicks(0);
                    target.setLastDamage(0.0);
                    target.damage(storedDamage, attacker);
                    attacker.sendMessage(ChatColor.DARK_PURPLE + "✦ DOOMCLEAVER: "
                            + ChatColor.RED + "RETURNED " + String.format(Locale.US, "%.2f", storedDamage)
                            + " damage to " + target.getName() + "!");
                    target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0),
                            30, .45, .65, .45, .16);
                    target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, .65f);
                });
            }
        }

        // Keep a custom axe hit from silently becoming a zero-damage hit.
        // Only apply this fallback when another modifier has reduced the raw hit to zero;
        // ordinary critical hits and Strength are otherwise left to Minecraft's damage calculation.
        if (e.getDamage() <= 0.0) e.setDamage(10.0);

        String comboKey = attacker.getUniqueId() + ":" + target.getUniqueId();
        long now = System.currentTimeMillis();
        long lastHit = doomcleaverLastHit.getOrDefault(comboKey, 0L);
        int combo = lastHit > 0 && now - lastHit <= 8000
                ? doomcleaverCombos.getOrDefault(comboKey, 0) + 1 : 1;
        doomcleaverCombos.put(comboKey, combo);
        doomcleaverLastHit.put(comboKey, now);

        if (combo >= 10) {
            doomcleaverCombos.remove(comboKey);
            doomcleaverLastHit.remove(comboKey);
            if (!ready(attacker, "doomcleaver-freeze", 60)) return;
            freezePlayer(target);
            attacker.sendMessage(ChatColor.DARK_PURPLE + "✦ DOOMCLEAVER: "
                    + ChatColor.AQUA + "10-HIT COMBO! " + target.getName()
                    + " is frozen for 10 seconds. Freeze cooldown: 60 seconds.");
            target.sendMessage(ChatColor.AQUA + "DOOMCLEAVER froze you for 10 seconds.");
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0f, 0.55f);
            target.getWorld().spawnParticle(Particle.SNOWFLAKE,
                    target.getLocation().add(0, 1, 0), 45, .45, .8, .45, .02);
        }
    }

    private void freezePlayer(Player target) {
        UUID id = target.getUniqueId();
        if (frozenPlayers.containsKey(id)) return;
        frozenPlayers.put(id, target.getLocation().clone());
        // Do not alter walk speed or movement attributes: those can remain stuck
        // if another plugin changes them during the freeze.
        target.setVelocity(new Vector(0, 0, 0));
        Bukkit.getScheduler().runTaskLater(this, () -> {
            frozenPlayers.remove(id);
            if (target.isOnline()) {
                target.setVelocity(new Vector(0, 0, 0));
                target.sendMessage(ChatColor.GREEN + "You can move again.");
            }
        }, 200L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFrozenPlayerMove(PlayerMoveEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Location anchor = frozenPlayers.get(id);
        if (anchor == null || e.getTo() == null) return;
        Location to = e.getTo();
        if (to.getX() != e.getFrom().getX() || to.getY() != e.getFrom().getY()
                || to.getZ() != e.getFrom().getZ()) {
            e.setTo(new Location(anchor.getWorld(), e.getFrom().getX(), e.getFrom().getY(),
                    e.getFrom().getZ(), to.getYaw(), to.getPitch()));
        }
    }

    private void activateShield(Player p) {
        if (!ready(p, "bulwark-last-stand", 180)) return;
        p.setInvulnerable(true);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, .8f, 1.35f);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 35, .55, .8, .55, .12);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 18, .45, .65, .45, .06);
        p.sendMessage(ChatColor.AQUA + "Last Stand activated.");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) p.setInvulnerable(false);
        }, 400L);
    }

    private boolean ready(Player p, String ability, int seconds) {
        String key = p.getUniqueId() + ":" + ability;
        long now = System.currentTimeMillis();
        long until = cooldowns.getOrDefault(key, 0L);
        if (until > now) {
            p.sendActionBar(ChatColor.RED + ability + " cooldown: " + ((until - now + 999) / 1000) + "s");
            return false;
        }
        cooldowns.put(key, now + seconds * 1000L);
        return true;
    }

    private List<LivingEntity> targets(Player p, double range, double minDot) {
        Vector look = p.getEyeLocation().getDirection().normalize();
        List<LivingEntity> found = new ArrayList<>();
        for (Entity entity : p.getNearbyEntities(range, range, range)) {
            if (!(entity instanceof LivingEntity target) || target == p || target.isDead()) continue;
            Vector toward = target.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector());
            if (toward.length() <= range && look.dot(toward.normalize()) >= minDot) found.add(target);
        }
        return found;
    }

    private boolean hasTempestAnywhere(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.MACE && isCustomWeapon(item)
                    && hasWeaponName(item, "TEMPEST")
                    && item.getItemMeta().getPersistentDataContainer()
                            .has(dashMaceKey, PersistentDataType.BYTE)) return true;
        }
        return false;
    }

    private boolean hasWeaponName(ItemStack item, String name) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName()
                && ChatColor.stripColor(meta.getDisplayName()).toUpperCase(Locale.ROOT)
                        .contains(name.toUpperCase(Locale.ROOT));
    }

    private void fireVoidbreakerSlice(Player p, boolean cleanSlice) {
        if (cleanSlice) {
            if (!ready(p, "voidbreaker-clean-slice", 80)) return;

            p.sendActionBar(ChatColor.LIGHT_PURPLE + "VOIDBREAKER: " + ChatColor.RED + "CLEAN SLICE!");
            World world = p.getWorld();
            Vector direction = p.getEyeLocation().getDirection().normalize();
            Location start = p.getEyeLocation().clone().add(direction.clone().multiply(1.0));
            world.playSound(start, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.55f);

            new BukkitRunnable() {
                Location point = start.clone();
                int travelTicks = 0;

                @Override public void run() {
                    if (!p.isOnline() || !p.getWorld().equals(world) || travelTicks++ >= 24) {
                        cancel();
                        return;
                    }
                    point.add(direction.clone().multiply(1.15));
                    Vector side = new Vector(-direction.getZ(), 0, direction.getX());
                    if (side.lengthSquared() < 0.0001) side = new Vector(1, 0, 0);
                    side.normalize();

                    for (int arc = -3; arc <= 3; arc++) {
                        Location particle = point.clone().add(side.clone().multiply(arc * .22));
                        world.spawnParticle(Particle.SWEEP_ATTACK, particle, 1, .04, .08, .04, 0);
                        world.spawnParticle(Particle.CRIT, particle, 3, .06, .08, .06, .025);
                    }
                    world.spawnParticle(Particle.END_ROD, point, 3, .04, .06, .04, .005);

                    for (Entity entity : world.getNearbyEntities(point, .85, .9, .85)) {
                        if (!(entity instanceof Player target) || target == p || target.isDead()) continue;
                        // Route ability damage through Bukkit's damage pipeline so Totems of Undying can activate.
                        // Massive raw hit: enough to overwhelm normal armor, while still using
                        // Bukkit's damage pipeline so a Totem of Undying can save the target.
                        target.setNoDamageTicks(0);
                        target.setLastDamage(0.0);
                        target.damage(1000.0, p);
                        target.setVelocity(target.getVelocity().add(direction.clone().multiply(.55)).setY(.12));
                        world.spawnParticle(Particle.SWEEP_ATTACK, target.getLocation().add(0, 1, 0),
                                14, .3, .45, .3, .02);
                        world.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, .55f);
                        cancel();
                        return;
                    }
                }
            }.runTaskTimer(this, 0L, 1L);
            return;
        }

        // VOID PULL: pull nearby players and visible block displays into a compact void orb.
        if (!ready(p, "voidbreaker-void-pull", 120)) return;
        World world = p.getWorld();
        Vector aimDirection = p.getEyeLocation().getDirection().normalize();
        org.bukkit.util.RayTraceResult aimHit = world.rayTraceBlocks(
                p.getEyeLocation(), aimDirection, 40.0, FluidCollisionMode.NEVER, true);
        Location center = aimHit != null
                ? new Location(world, aimHit.getHitPosition().getX(),
                        aimHit.getHitPosition().getY(), aimHit.getHitPosition().getZ())
                : p.getEyeLocation().clone().add(aimDirection.multiply(20.0));
        final double radius = 40.0;
        final int maxBlocks = 1000;
        List<Player> caught = new ArrayList<>();
        for (Player target : world.getPlayers()) {
            if (target.equals(p) || target.isDead()
                    || target.getLocation().distanceSquared(center) > radius * radius) continue;
            caught.add(target);
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 400, 1, false, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 400, 0, false, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 400, 0, false, true, true));
        }

        // Scan the ENTIRE sphere and reservoir-sample blocks across it, instead of
        // stopping at the first side of the scan. This spreads the pulled blocks
        // throughout the full 40-block radius while keeping the visual cap at 1,000.
        List<Location> blocks = new ArrayList<>();
        int eligibleBlocksSeen = 0;
        int minX = center.getBlockX() - 40, maxX = center.getBlockX() + 40;
        int minY = Math.max(world.getMinHeight(), center.getBlockY() - 40);
        int maxY = Math.min(world.getMaxHeight() - 1, center.getBlockY() + 40);
        int minZ = center.getBlockZ() - 40, maxZ = center.getBlockZ() + 40;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                // Never force-load distant chunks just to collect blocks.
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    double dx = x + .5 - center.getX();
                    double dy = y + .5 - center.getY();
                    double dz = z + .5 - center.getZ();
                    if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                    org.bukkit.block.Block block = world.getBlockAt(x, y, z);
                    Material material = block.getType();
                    if (!material.isSolid() || block.getState() instanceof org.bukkit.block.TileState
                            || material == Material.BEDROCK || material == Material.BARRIER
                            || material == Material.END_PORTAL || material == Material.END_PORTAL_FRAME
                            || material == Material.COMMAND_BLOCK || material == Material.CHAIN_COMMAND_BLOCK
                            || material == Material.REPEATING_COMMAND_BLOCK || material == Material.STRUCTURE_BLOCK
                            || material == Material.JIGSAW) continue;

                    eligibleBlocksSeen++;
                    if (blocks.size() < maxBlocks) {
                        blocks.add(block.getLocation());
                    } else {
                        int replacement = ThreadLocalRandom.current().nextInt(eligibleBlocksSeen);
                        if (replacement < maxBlocks) blocks.set(replacement, block.getLocation());
                    }
                }
            }
        }
        Collections.shuffle(blocks, ThreadLocalRandom.current());

        p.sendActionBar(ChatColor.LIGHT_PURPLE + "VOIDBREAKER: " + ChatColor.DARK_PURPLE + "VOID PULL!");
        p.sendMessage(ChatColor.DARK_PURPLE + "VOID PULL: " + blocks.size()
                + " blocks pulled, " + caught.size() + " player(s) trapped for 20 seconds.");
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, .9f, .55f);
        world.spawnParticle(Particle.SQUID_INK, center.clone().add(0, 1, 0),
                90, 2.0, 1.5, 2.0, .08);

        new BukkitRunnable() {
            int tick = 0;
            int blockIndex = 0;
            final List<BlockDisplay> flyingBlocks = new ArrayList<>();
            final Location orbCenter = center.clone().add(0, 1.0, 0);

            @Override public void run() {
                if (!p.isOnline() || !p.getWorld().equals(world)) {
                    for (BlockDisplay display : flyingBlocks) if (display.isValid()) display.remove();
                    for (Player target : caught) {
                        if (target.isOnline()) target.setGravity(true);
                    }
                    cancel();
                    return;
                }

                // Pull players inward gradually, then keep them evenly spaced around the orb.
                // Each player gets a different orbit angle so nobody is teleported into a pile.
                if (tick < 400) {
                    for (int playerIndex = 0; playerIndex < caught.size(); playerIndex++) {
                        Player target = caught.get(playerIndex);
                        if (!target.isOnline() || target.isDead() || !target.getWorld().equals(world)) continue;
                        double angle = (Math.PI * 2.0 * playerIndex / Math.max(1, caught.size()))
                                + tick * .018;
                        double startingRadius = Math.max(3.0,
                                target.getLocation().distance(orbCenter));
                        double pullProgress = Math.min(1.0, tick / 120.0);
                        double orbitRadius = startingRadius + (2.8 - startingRadius) * pullProgress;
                        double height = .8 + Math.sin(tick * .035 + playerIndex) * .22;
                        Location orbit = orbCenter.clone().add(
                                Math.cos(angle) * orbitRadius, height,
                                Math.sin(angle) * orbitRadius);
                        orbit.setDirection(orbCenter.toVector().subtract(orbit.toVector()));
                        target.setGravity(false);
                        target.setFallDistance(0);
                        target.setVelocity(new Vector(0, 0, 0));
                        target.teleport(orbit);
                        if (tick % 3 == 0) {
                            world.spawnParticle(Particle.SQUID_INK, orbit.clone().add(0, .7, 0),
                                    3, .18, .25, .18, .005);
                        }
                    }
                }

                // Break each real block with its own particles, then draw its visible fragment
                // slowly toward the orb. A small batch keeps the pull effect gradual.
                int processed = 0;
                while (blockIndex < blocks.size() && processed++ < 5) {
                    Location blockLocation = blocks.get(blockIndex++);
                    org.bukkit.block.Block block = world.getBlockAt(blockLocation);
                    if (block.getType().isAir() || block.getState() instanceof org.bukkit.block.TileState) continue;
                    org.bukkit.block.data.BlockData data = block.getBlockData().clone();
                    Location blockCenter = blockLocation.clone().add(.5, .5, .5);
                    world.spawnParticle(Particle.BLOCK, blockCenter, 12, .28, .28, .28, .12, data);
                    if (blockIndex % 8 == 0) {
                        world.playSound(blockCenter, block.getBlockData().getSoundGroup().getBreakSound(),
                                .45f, 1.15f);
                    }
                    BlockDisplay display = world.spawn(blockCenter,
                            BlockDisplay.class, entity -> {
                                entity.setBlock(data);
                                entity.setGravity(false);
                                entity.setInvulnerable(true);
                                entity.setPersistent(false);
                                entity.setInterpolationDuration(3);
                                entity.setTeleportDuration(3);
                            });
                    flyingBlocks.add(display);
                    block.setType(Material.AIR, false);
                }

                Iterator<BlockDisplay> displayIterator = flyingBlocks.iterator();
                while (displayIterator.hasNext()) {
                    BlockDisplay display = displayIterator.next();
                    if (!display.isValid()) {
                        displayIterator.remove();
                        continue;
                    }
                    Vector towardOrb = orbCenter.toVector().subtract(display.getLocation().toVector());
                    if (towardOrb.lengthSquared() < .42) {
                        display.remove();
                        displayIterator.remove();
                    } else {
                        display.teleport(display.getLocation().add(towardOrb.multiply(.035)));
                    }
                }

                world.spawnParticle(Particle.SQUID_INK, orbCenter, 30, .55, .65, .55, .025);
                world.spawnParticle(Particle.SMOKE, orbCenter, 22, .45, .5, .45, .02);
                world.spawnParticle(Particle.PORTAL, orbCenter, 32, .6, .6, .6, .08);
                tick++;

                if (tick >= 400 && blockIndex >= blocks.size() && flyingBlocks.isEmpty()) {
                    for (Player target : caught) {
                        if (target.isOnline()) target.setGravity(true);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void skyDash(Player p, ItemStack item) {
        if (!item.getItemMeta().getPersistentDataContainer().has(dashMaceKey, PersistentDataType.BYTE)) {
            p.sendMessage(ChatColor.GRAY + "This mace has no dash enchantment.");
            return;
        }
        if (!ready(p, "tempest-sky-dash", 10)) return;
        Vector direction = p.getEyeLocation().getDirection().normalize().multiply(1.85);
        p.setVelocity(direction);
        p.setFallDistance(0);
        UUID dashId = p.getUniqueId();
        tempestDashPending.add(dashId);
        // If the player lands without a MACE_SMASH hit, leave the 10-second cooldown intact.
        new BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (!p.isOnline() || !tempestDashPending.contains(dashId) || ticks++ >= 60) {
                    cancel();
                    return;
                }
                if (ticks > 2 && p.isOnGround()) {
                    tempestDashPending.remove(dashId);
                    cancel();
                }
            }
        }.runTaskTimer(this, 1L, 1L);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, .8f, 1.25f);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 22, .3, .25, .3, .08);
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation(), 28, .45, .5, .45, .12);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation(), 14, .35, .4, .35, .08);
        float windPitch = 0.75f + (float) Math.random() * 0.9f;
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, windPitch);
    }

    private void throwHarpoon(Player p) {
        if (!ready(p, "skypiercer-harpoon", 20)) return;

        World world = p.getWorld();
        Vector direction = p.getEyeLocation().getDirection().normalize();
        Location launch = p.getEyeLocation().clone();
        p.sendMessage(ChatColor.AQUA + "✦ SKYPIERCER: " + ChatColor.WHITE
                + "HARPOON THROWN!");
        world.playSound(launch, Sound.ITEM_TRIDENT_THROW, 1.0f, 0.8f);

        new BukkitRunnable() {
            Location point = launch.clone();
            int ticks = 0;

            @Override public void run() {
                if (!p.isOnline() || !p.getWorld().equals(world) || ticks++ >= 30) {
                    cancel();
                    return;
                }
                point.add(direction.clone().multiply(1.15));
                world.spawnParticle(Particle.CRIT, point, 5, .08, .08, .08, .02);
                world.spawnParticle(Particle.SWEEP_ATTACK, point, 1, .05, .05, .05, 0);
                world.spawnParticle(Particle.CLOUD, point, 2, .08, .08, .08, .01);

                if (point.getBlock().getType().isSolid()) {
                    world.playSound(point, Sound.BLOCK_CHAIN_HIT, .8f, 1.2f);
                    cancel();
                    return;
                }

                for (Entity entity : world.getNearbyEntities(point, .8, .8, .8)) {
                    if (!(entity instanceof Player target) || target == p || !target.isOnline()) continue;

                    target.damage(34.82, p);
                    target.setVelocity(new Vector(0, 0, 0));
                    world.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0),
                            18, .35, .5, .35, .08);
                    world.playSound(target.getLocation(), Sound.ITEM_TRIDENT_HIT, 1.0f, .75f);
                    p.sendMessage(ChatColor.AQUA + "✦ SKYPIERCER: " + ChatColor.WHITE
                            + "TARGET IMPALED — REELING IN!");

                    new BukkitRunnable() {
                        int reelTicks = 0;

                        @Override public void run() {
                            if (!p.isOnline() || !target.isOnline()
                                    || !p.getWorld().equals(target.getWorld()) || target.isDead()
                                    || reelTicks++ >= 12) {
                                cancel();
                                return;
                            }
                            Vector pull = p.getLocation().add(0, 1, 0).toVector()
                                    .subtract(target.getLocation().toVector());
                            if (pull.lengthSquared() < 2.25) {
                                target.setVelocity(new Vector(0, .12, 0));
                                cancel();
                                return;
                            }
                            target.setVelocity(pull.normalize().multiply(1.05).setY(.28));
                            target.getWorld().spawnParticle(Particle.CRIT,
                                    target.getLocation().add(0, 1, 0), 3, .12, .18, .12, .01);
                        }
                    }.runTaskTimer(PvpLivesPlugin.this, 0L, 2L);

                    cancel();
                    return;
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void tidalCrash(Player p) {
        if (!ready(p, "tidal-crash", 18)) return;
        Vector direction = p.getLocation().getDirection().setY(0).normalize();
        if (direction.lengthSquared() < 0.01) direction = new Vector(0, 0, 1);
        Location center = p.getLocation().clone().add(direction.multiply(4.0)).add(0, .5, 0);
        World world = p.getWorld();

        // Catch entities in the whirlpool area around its center, not only in a narrow look cone.
        List<LivingEntity> caught = new ArrayList<>();
        Map<UUID, Boolean> gravityStates = new HashMap<>();
        for (Entity entity : world.getNearbyEntities(center, 5.5, 4.5, 5.5)) {
            if (!(entity instanceof LivingEntity target) || target == p || target.isDead()) continue;
            caught.add(target);
            gravityStates.put(target.getUniqueId(), target.hasGravity());
            target.setGravity(false);
            target.setFallDistance(0);
            target.damage(41.67, p);
        }

        p.sendMessage(ChatColor.AQUA + "✦ TIDEBREAKER: " + ChatColor.WHITE
                + "WHIRLPOOL! " + caught.size() + " target(s) caught.");
        world.playSound(p.getLocation(), Sound.BLOCK_CONDUIT_ACTIVATE, 1.2f, .7f);
        world.playSound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.2f, .65f);
        world.spawnParticle(Particle.FLASH, center, 1);

        // Five-second vertical water tornado. Targets orbit the center and remain suspended.
        new BukkitRunnable() {
            int tick = 0;
            final Map<UUID, Double> angles = new HashMap<>();

            @Override public void run() {
                if (tick >= 100 || !p.isOnline() || !world.equals(p.getWorld())) {
                    for (LivingEntity target : caught) {
                        if (target.isValid() && !target.isDead()) {
                            target.setGravity(gravityStates.getOrDefault(target.getUniqueId(), true));
                            target.setVelocity(new Vector(0, .12, 0));
                            target.setFallDistance(0);
                        }
                    }
                    cancel();
                    return;
                }

                // Four dense spiral arms, rising from the base to the top of the funnel.
                for (int arm = 0; arm < 4; arm++) {
                    for (int layer = 0; layer < 12; layer++) {
                        double angle = tick * .19 + arm * (Math.PI / 2.0) + layer * .24;
                        double radius = 3.6 - layer * .19;
                        double y = layer * .38 + (tick % 10) * .035;
                        Location point = center.clone().add(Math.cos(angle) * radius, y,
                                Math.sin(angle) * radius);
                        world.spawnParticle(Particle.SPLASH, point, 7, .16, .18, .16, .035);
                        world.spawnParticle(Particle.BUBBLE, point, 5, .12, .14, .12, .025);
                        world.spawnParticle(Particle.CLOUD, point, 2, .10, .12, .10, .01);
                    }
                }
                world.spawnParticle(Particle.BUBBLE_COLUMN_UP, center.clone().add(0, 1.0, 0),
                        30, .75, .9, .75, .04);
                world.spawnParticle(Particle.SPLASH, center.clone().add(0, .15, 0),
                        45, 1.5, .12, 1.5, .05);
                world.spawnParticle(Particle.DRIPPING_WATER, center.clone().add(0, 2.0, 0),
                        14, 1.2, 1.1, 1.2, .01);

                Iterator<LivingEntity> iterator = caught.iterator();
                while (iterator.hasNext()) {
                    LivingEntity target = iterator.next();
                    if (!target.isValid() || target.isDead() || !target.getWorld().equals(world)) {
                        iterator.remove();
                        continue;
                    }
                    double angle = angles.getOrDefault(target.getUniqueId(),
                            Math.atan2(target.getLocation().getZ() - center.getZ(),
                                    target.getLocation().getX() - center.getX()));
                    angle += .30;
                    angles.put(target.getUniqueId(), angle);
                    double radius = Math.max(.7, Math.min(2.8, target.getLocation().distance(center) * .72));
                    double height = .8 + (tick / 100.0) * 3.2;
                    Location orbit = center.clone().add(Math.cos(angle) * radius, height,
                            Math.sin(angle) * radius);
                    Vector movement = orbit.toVector().subtract(target.getLocation().toVector())
                            .multiply(.32);
                    movement.setY(Math.max(.16, Math.min(.42, .20 + (height - target.getLocation().getY()
                            + center.getY()) * .08)));
                    target.setVelocity(movement);
                    target.setFallDistance(0);
                    if (tick % 5 == 0) {
                        Location splashAt = target.getLocation().add(0, .8, 0);
                        world.spawnParticle(Particle.SPLASH, splashAt, 18, .35, .4, .35, .045);
                        world.spawnParticle(Particle.BUBBLE, splashAt, 12, .25, .35, .25, .03);
                    }
                }

                if (tick % 20 == 0) {
                    world.playSound(center, Sound.ENTITY_PLAYER_SPLASH, .9f, .6f + tick * .004f);
                }
                tick++;
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void beginStormloaderCharge(Player player) {
        UUID id = player.getUniqueId();
        if (!ready(player, "stormloader-rapid-fire", 60)) return;
        player.sendMessage(ChatColor.YELLOW + "STORMLOADER charging... Keep it equipped for 10 seconds.");
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, .9f, .8f);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline()) return;
            ItemStack held = player.getInventory().getItemInMainHand();
            if (held.getType() != Material.CROSSBOW || !isCustomWeapon(held)
                    || !hasWeaponName(held, "STORMLOADER")) {
                player.sendMessage(ChatColor.RED + "STORMLOADER charge cancelled: keep the crossbow in your main hand.");
                return;
            }
            player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ STORMLOADER: " + ChatColor.RED + "RAPID FIRE!");
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1.0f, 1.6f);
            new BukkitRunnable() {
                int ticks = 0;
                @Override public void run() {
                    if (!player.isOnline() || ticks >= 200) {
                        cancel();
                        return;
                    }
                    ItemStack current = player.getInventory().getItemInMainHand();
                    if (current.getType() != Material.CROSSBOW || !isCustomWeapon(current)
                            || !hasWeaponName(current, "STORMLOADER")) {
                        player.sendMessage(ChatColor.RED + "STORMLOADER rapid fire ended.");
                        cancel();
                        return;
                    }
                    int arrowSlot = findArrowSlot(player);
                    boolean infiniteAmmo = current.containsEnchantment(Enchantment.INFINITY);
                    if (arrowSlot < 0 && !infiniteAmmo) {
                        player.sendMessage(ChatColor.RED + "STORMLOADER stopped: you're out of arrows.");
                        cancel();
                        return;
                    }
                    if (!infiniteAmmo) consumeArrow(player, arrowSlot);
                    Arrow shot = player.launchProjectile(Arrow.class);
                    shot.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(3.6));
                    shot.setDamage(4.0);
                    shot.addCustomEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 0), true);
                    shot.setCritical(true);
                    player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, .7f, 1.8f);
                    player.getWorld().spawnParticle(Particle.CRIT, player.getEyeLocation(), 3, .08, .08, .08, .04);
                    ticks += 2;
                }
            }.runTaskTimer(this, 0L, 2L);
        }, 200L);
    }

    private int findArrowSlot(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != null && stack.getType() == Material.ARROW && stack.getAmount() > 0) return slot;
        }
        return -1;
    }

    private void consumeArrow(Player player, int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack == null) return;
        if (stack.getAmount() <= 1) player.getInventory().setItem(slot, null);
        else stack.setAmount(stack.getAmount() - 1);
    }

    @EventHandler public void onBowHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Arrow arrow) || !(arrow.getShooter() instanceof Player shooter)) return;
        Long until = bowCharged.remove(shooter.getUniqueId());
        if (until == null || until < System.currentTimeMillis()) return;
        Location at = arrow.getLocation();
        at.getWorld().createExplosion(at, 3.5f, false, true, shooter);
        at.getWorld().spawnParticle(Particle.EXPLOSION, at, 1);
        at.getWorld().spawnParticle(Particle.CRIT, at, 24, .8, .5, .8, .15);
        at.getWorld().spawnParticle(Particle.FLAME, at, 18, .65, .4, .65, .04);
        at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 16, .7, .5, .7, .08);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, .7f, 1.35f);
        for (Entity entity : at.getWorld().getNearbyEntities(at, 3, 3, 3)) {
            if (entity instanceof LivingEntity target && target != shooter) {
                target.damage(32.0, shooter);
                Vector push = target.getLocation().toVector().subtract(at.toVector()).normalize().multiply(.55).setY(.2);
                target.setVelocity(target.getVelocity().add(push));
            }
        }
        arrow.remove();
    }

    private boolean handleLivesCommand(Player sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.GOLD + "Your lives: " + ChatColor.RED + "❤".repeat(Math.max(0, lives(sender))));
            sender.sendMessage(ChatColor.GRAY + "Lives system: " + (livesSystemEnabled ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
            sender.sendMessage(ChatColor.YELLOW + "Use /listsmp lives <player> to check another player.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("off")) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            livesSystemEnabled = false;
            getConfig().set("lives-system-enabled", false);
            saveConfig();
            lifeDisplayEnabled = false;
            getConfig().set("life-display-enabled", false);
            saveConfig();
            refreshLifeHearts();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getGameMode() == GameMode.SPECTATOR && lives(online) <= 0) online.setGameMode(GameMode.SURVIVAL);
            }
            Bukkit.broadcastMessage(ChatColor.RED + "The lives system has been disabled. Saved life totals are preserved.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("on")) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            livesSystemEnabled = true;
            lifeDisplayEnabled = true;
            getConfig().set("lives-system-enabled", true);
            getConfig().set("life-display-enabled", true);
            saveConfig();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (lives(online) <= 0) online.setGameMode(GameMode.SPECTATOR);
            }
            refreshLifeHearts();
            Bukkit.broadcastMessage(ChatColor.GREEN + "The lives system has been enabled.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("randomnpcs")) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            int count = randomizeNpcs(List.of(sender.getWorld()));
            sender.sendMessage(ChatColor.GREEN + "Randomized lives for " + count + " loaded NPCs in this world (1–2).");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("randomallnpcs")) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            int count = randomizeNpcs(Bukkit.getWorlds());
            sender.sendMessage(ChatColor.GREEN + "Randomized lives for " + count + " loaded NPCs across all loaded worlds (1–2).");
            return true;
        }
                if (args.length == 1) {
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) sender.sendMessage(ChatColor.RED + "That player is not online.");
            else sender.sendMessage(ChatColor.GOLD + target.getName() + "'s lives: " + ChatColor.RED + "❤".repeat(Math.max(0, lives(target))));
            return true;
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("add")
                || args[0].equalsIgnoreCase("remove"))) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage(ChatColor.RED + "That player is not online."); return true; }
            int amount;
            try { amount = Integer.parseInt(args[2]); }
            catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Amount must be a whole number."); return true; }
            if (amount < 0 || amount > 2) { sender.sendMessage(ChatColor.RED + "Amount must be between 0 and 2 (maximum lives: 2)."); return true; }
            int next = args[0].equalsIgnoreCase("set") ? amount
                    : args[0].equalsIgnoreCase("add") ? lives(target) + amount : Math.max(0, lives(target) - amount);
            setLives(target, next);
            sender.sendMessage(ChatColor.GREEN + "Updated " + target.getName() + "'s life hearts.");
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("random")) {
            if (!sender.hasPermission("pvplives.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage(ChatColor.RED + "That player is not online."); return true; }
            int amount = randomLives();
            setLives(target, amount);
            sender.sendMessage(ChatColor.GREEN + "Randomized " + target.getName() + "'s life hearts.");
            return true;
        }
        sender.sendMessage(ChatColor.YELLOW + "Lives: /listsmp lives [player|set|add|remove|random|on|off|randomnpcs|randomallnpcs]");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("listsmp")) {
            if (!sender.isOp()) return Collections.emptyList();
            if (args.length == 1) return partialMatches(args[0], List.of("help", "items", "lives", "reset"));
            if (args.length == 2 && args[0].equalsIgnoreCase("reset"))
                return partialMatches(args[1], List.of("cooldown"));
            if (args.length == 2 && args[0].equalsIgnoreCase("lives"))
                return partialMatches(args[1], List.of("on", "off", "randomnpcs", "randomallnpcs", "set", "add", "remove", "random"));
            if (args.length == 3 && args[0].equalsIgnoreCase("lives")
                    && (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("add")
                    || args[1].equalsIgnoreCase("remove") || args[1].equalsIgnoreCase("random")))
                return partialMatches(args[2], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
            if (args.length == 4 && args[0].equalsIgnoreCase("lives")
                    && (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("add")
                    || args[1].equalsIgnoreCase("remove")))
                return partialMatches(args[3], List.of("0", "1", "2"));
            return Collections.emptyList();
        }
        if (command.getName().equalsIgnoreCase("pvpitems")) {
            if (!sender.hasPermission("pvplives.admin")) return Collections.emptyList();
            if (args.length == 1) return partialMatches(args[0], List.of("mace", "reset"));
            if (args.length == 2 && args[0].equalsIgnoreCase("reset"))
                return partialMatches(args[1], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
            return Collections.emptyList();
        }
        return Collections.emptyList();
    }

    private List<String> partialMatches(String token, Collection<String> choices) {
        List<String> matches = new ArrayList<>();
        StringUtil.copyPartialMatches(token, choices, matches);
        Collections.sort(matches);
        return matches;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (command.getName().equalsIgnoreCase("listsmp")) {
            if (!p.isOp()) {
                p.sendMessage(ChatColor.RED + "Only operators can use /listsmp commands.");
                return true;
            }
            if (args.length == 0) {
                openListSmpMenu(p);
            } else if (args.length == 1 && args[0].equalsIgnoreCase("items")) {
                openWeaponMenu(p);
            } else if (args.length >= 1 && args[0].equalsIgnoreCase("lives")) {
                return handleLivesCommand(p, Arrays.copyOfRange(args, 1, args.length));
            } else if (args.length == 2 && args[0].equalsIgnoreCase("reset")
                    && args[1].equalsIgnoreCase("cooldown")) {
                if (!p.hasPermission("pvplives.admin")) {
                    p.sendMessage(ChatColor.RED + "You need pvplives.admin to reset everyone's cooldowns.");
                    return true;
                }
                cooldowns.clear();
                bowCharged.clear();
                Bukkit.broadcastMessage(ChatColor.GREEN + "✦ All weapon cooldowns have been reset by " + p.getName() + "!");
            } else if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
                p.sendMessage(ChatColor.GOLD + "ListSMP commands:");
                p.sendMessage(ChatColor.YELLOW + "/listsmp items");
                p.sendMessage(ChatColor.YELLOW + "/listsmp lives [player]");
                p.sendMessage(ChatColor.YELLOW + "/listsmp lives set|add|remove <player> <amount>");
                p.sendMessage(ChatColor.YELLOW + "/listsmp lives random <player>");
                p.sendMessage(ChatColor.YELLOW + "/listsmp lives on|off|randomnpcs|randomallnpcs");
                p.sendMessage(ChatColor.YELLOW + "/listsmp reset cooldown");
            } else {
                p.sendMessage(ChatColor.YELLOW + "Use /listsmp help to see all ListSMP commands.");
            }
            return true;
        }
        if (!p.hasPermission("pvplives.admin")) { p.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("mace")) {
            ItemStack mace = createDashMace();
            p.getInventory().addItem(mace);
            p.sendMessage(ChatColor.GREEN + "TEMPEST given.");
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { p.sendMessage(ChatColor.RED + "Player must be online."); return true; }
            setLives(target, 2);
            p.sendMessage(ChatColor.GREEN + "Lives reset for " + target.getName() + ".");
            return true;
        }
        p.sendMessage(ChatColor.YELLOW + "Usage: /pvpitems mace | /pvpitems reset <player>");
        return true;
    }
}
