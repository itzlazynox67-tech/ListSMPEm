package com.listsmp.pvp;

import org.bukkit.NamespacedKey;
import net.kyori.adventure.text.Component;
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
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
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
    private final Set<UUID> skyrendDashPending = ConcurrentHashMap.newKeySet();
    private final Set<UUID> skyrendChainLaunched = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> skyrendDashHitStreak = new ConcurrentHashMap<>();
    private final Set<UUID> skyrendChainAirborneWatch = ConcurrentHashMap.newKeySet();
    private final Set<UUID> skyrendDoubleJumpUsed = ConcurrentHashMap.newKeySet();
    private final Set<UUID> skyrendFlightGranted = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> creatorsHelmetCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creatorsHelmetLastSneakClick = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creatorsVeilActive = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creatorsChestChargeExpiry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creatorsLeggingsCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> creatorsForwardHeld = new ConcurrentHashMap<>();
    private final Map<UUID, Long> creatorsLastForwardTap = new ConcurrentHashMap<>();
    private final Set<UUID> creatorsBootsAirborne = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Double> creatorsBootsPeakY = new ConcurrentHashMap<>();
    private final Map<UUID, Location> frozenPlayers = new ConcurrentHashMap<>();
    private boolean lifeDisplayEnabled = true;
    private boolean livesSystemEnabled = true;
    private int startingLives = 2;
    private boolean deathSoundEnabled = true;
    private float deathSoundVolume = 1.0f;
    private float deathSoundPitch = 1.0f;
    private int doomcleaverWindowSeconds = 5;
    private int doomcleaverCooldownSeconds = 120;
    private boolean skyrendFallDamageEnabled = true;
    private double skyrendDoubleJumpForward = 1.00;
    private NamespacedKey dashMaceKey;
    private NamespacedKey customMenuItemKey;
    private NamespacedKey harpoonProjectileKey;
    private NamespacedKey riftbornProjectileKey;
    private NamespacedKey skyfallArmorKey;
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
        skyrendFallDamageEnabled = getConfig().getBoolean("abilities.skyrend.fall-damage-immunity", true);
        skyrendDoubleJumpForward = Math.max(0.0, Math.min(3.0,
                getConfig().getDouble("abilities.skyrend.double-jump-forward", 1.00)));
        dashMaceKey = new NamespacedKey(this, "dash_mace");
        customMenuItemKey = new NamespacedKey(this, "listsmp_custom_item");
        harpoonProjectileKey = new NamespacedKey(this, "skypiercer_harpoon_projectile");
        riftbornProjectileKey = new NamespacedKey(this, "riftborn_shuriken_projectile");
        skyfallArmorKey = new NamespacedKey(this, "skyfall_armor_piece");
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
        // Skyrend grants one mid-air jump while the mace is anywhere in the inventory.
        new BukkitRunnable() {
            @Override public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    UUID id = player.getUniqueId();
                    if (player.getGameMode() == GameMode.CREATIVE
                            || player.getGameMode() == GameMode.SPECTATOR
                            || !hasSkyrendAnywhere(player)) {
                        skyrendDoubleJumpUsed.remove(id);
                        if (skyrendFlightGranted.remove(id)) player.setAllowFlight(false);
                        continue;
                    }
                    if (player.isOnGround()) {
                        skyrendDoubleJumpUsed.remove(id);
                        if (skyrendFlightGranted.remove(id)) player.setAllowFlight(false);
                    } else if (!skyrendDoubleJumpUsed.contains(id) && !player.getAllowFlight()) {
                        player.setAllowFlight(true);
                        skyrendFlightGranted.add(id);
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
        // The special death sound is reserved for a player who had exactly one life
        // remaining before this death.
        boolean finalLifeDeath = lives(p) == 1;
        lives.put(p.getUniqueId(), Math.max(0, lives(p) - 1));
        saveLives();
        Bukkit.getScheduler().runTask(this, this::refreshLifeHearts);
        if (finalLifeDeath) {
            e.setDeathMessage(null);
            if (deathSoundEnabled) {
                // Play independently at every online player's location so it is global,
                // including listeners in other worlds or far away from the death.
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
        // Every custom weapon gets a dedicated item model ID in the listsmp namespace.
        // IDs use the weapon name in lowercase with spaces converted to underscores.
        meta.setItemModel(new NamespacedKey("listsmp",
                name.toLowerCase(Locale.ROOT).replace(' ', '_')));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createDashMace() {
        ItemStack mace = new ItemStack(Material.MACE);
        ItemMeta meta = mace.getItemMeta();
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.DENSITY, 5, true);
        meta.addEnchant(Enchantment.WIND_BURST, 2, true);
        meta.getPersistentDataContainer().set(dashMaceKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(customMenuItemKey, PersistentDataType.BYTE, (byte) 1);
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "✦ " + ChatColor.GOLD + "SKYREND" + ChatColor.LIGHT_PURPLE + " ✦");
        meta.setLore(List.of(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━",
                ChatColor.AQUA + "✧ Ability: " + ChatColor.WHITE + "Sky Dash",
                ChatColor.GRAY + "Enchantments: " + ChatColor.YELLOW + "Density V, Wind Burst II",
                ChatColor.GRAY + "Cooldown: " + ChatColor.YELLOW + "10 seconds (resets on a successful smash; a miss starts the cooldown)",
                ChatColor.GRAY + "Unbreakable",
                ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━"));
        meta.setItemModel(new NamespacedKey("listsmp", "skyrend"));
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
                "CHAIN LIGHTNING", "Sneak + right-click to strike the player you aim at, then chain lightning to up to 2 nearby players  •  18s cooldown"));
        menu.setItem(14, menuItem(Material.BOW, "DRAGONFIRE BOW",
                "EXPLOSIVE SHOT", "Explosive arrow impact  •  No cooldown"));
        menu.setItem(15, menuItem(Material.CROSSBOW, "STORMLOADER",
                "RAPID FIRE", "Harming I arrows during rapid fire  •  60s cooldown"));
        menu.setItem(16, menuItem(Material.SHIELD, "BULWARK",
                "LAST STAND", "Temporary invulnerability  •  3-minute cooldown"));
        menu.setItem(17, menuItem(Material.NETHERITE_SPEAR, "SKYPIERCER",
                "HARPOON", "Sneak + right-click to throw and reel a hit player toward you  •  20s cooldown"));
        menu.setItem(22, menuItem(Material.NETHERITE_INGOT, "RIFTBORN",
                "NETHERITE SHURIKEN DISC", "Right-click: launch a volley of 10 shuriken discs  •  4 hearts per hit  •  Discs return through a purple rift  •  15s cooldown"));
        // Creator armor pieces are directly claimable from /listsmp items.
        menu.setItem(18, createSkyfallPiece(Material.DIAMOND_HELMET, "helmet",
                "Phantom Veil: double-tap Shift to become truly invisible for 8 seconds (30s cooldown)"));
        menu.setItem(19, createSkyfallPiece(Material.DIAMOND_CHESTPLATE, "chestplate",
                "Second Wind: landing a hit restores half a heart"));
        menu.setItem(20, createSkyfallPiece(Material.DIAMOND_LEGGINGS, "leggings",
                "Blink Step: press Shift once to teleport up to 12 blocks forward without passing through walls (12s cooldown)"));
        menu.setItem(21, createSkyfallPiece(Material.DIAMOND_BOOTS, "boots",
                "Double Jump + Ground Smash after falls of 5+ blocks (12 hearts) + no fall damage"));
        player.openInventory(menu);
    }

    @EventHandler public void onWeaponMenuClick(InventoryClickEvent e) {
        if (!WEAPON_MENU_TITLE.equals(e.getView().getTitle())) return;
        e.setCancelled(true);
        if (e.getRawSlot() < 0 || e.getRawSlot() >= e.getView().getTopInventory().getSize()) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        // Clone the actual menu item so its item model, name, lore, and persistent
        // metadata are retained on the claimed weapon.
        ItemStack reward = clicked.clone();
        reward.setAmount(1);
        applyMaxEnchants(reward);
        ItemMeta rewardMeta = reward.getItemMeta();
        rewardMeta.getPersistentDataContainer().set(customMenuItemKey, PersistentDataType.BYTE, (byte) 1);
        reward.setItemMeta(rewardMeta);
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
    public void onSkyrendDoubleJump(PlayerToggleFlightEvent e) {
        Player player = e.getPlayer();
        UUID id = player.getUniqueId();

        // Never interfere with legitimate creative/spectator flight.
        if (player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) return;

        // Any flight toggle outside the one permitted SKYREND air-jump is blocked.
        if (!hasSkyrendAnywhere(player) || player.isOnGround()
                || skyrendDoubleJumpUsed.contains(id) || !skyrendFlightGranted.contains(id)) {
            e.setCancelled(true);
            player.setFlying(false);
            player.setAllowFlight(false);
            skyrendFlightGranted.remove(id);
            return;
        }

        e.setCancelled(true);
        player.setFlying(false);
        player.setAllowFlight(false);
        skyrendFlightGranted.remove(id);
        skyrendDoubleJumpUsed.add(id);
        // Bliss-style puff: a quick forward-and-upward air burst, rather than
        // a second vertical jump. Keep some of the player's existing momentum.
        Vector look = player.getEyeLocation().getDirection().setY(0);
        if (look.lengthSquared() < 0.0001) {
            look = player.getVelocity().clone().setY(0);
        }
        if (look.lengthSquared() < 0.0001) look = new Vector(0, 0, 1);
        look.normalize();

        Vector velocity = player.getVelocity().multiply(0.25);
        velocity.setX(velocity.getX() + look.getX() * skyrendDoubleJumpForward);
        velocity.setZ(velocity.getZ() + look.getZ() * skyrendDoubleJumpForward);
        velocity.setY(0.58);
        player.setVelocity(velocity);
        player.setFallDistance(0);
        Location puff = player.getLocation().add(0, 0.45, 0);
        World puffWorld = player.getWorld();
        puffWorld.playSound(puff, Sound.ENTITY_BREEZE_JUMP, 1.0f, 1.8f);
        particleRing(puffWorld, puff, 0.7, 10, Particle.CLOUD, null, 0.0);
        puffWorld.spawnParticle(Particle.CLOUD,
                puff.clone().add(look.clone().multiply(-0.65)), 4, .14, .08, .14, .02);
        puffWorld.spawnParticle(Particle.ELECTRIC_SPARK,
                puff.clone().add(0, .25, 0), 4, .14, .18, .14, .025);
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
            case MACE -> {
                if (hasWeaponName(item, "SKYREND") && p.isSneaking()) {
                    e.setCancelled(true);
                    skyrendRepulse(p);
                } else {
                    skyDash(p, item);
                }
            }
            case TRIDENT -> {
                if (p.isSneaking()) {
                    e.setCancelled(true);
                    tidalCrash(p);
                }
            }
            case NETHERITE_INGOT -> {
                if (hasWeaponName(item, "RIFTBORN")) {
                    e.setCancelled(true);
                    throwRiftbornVolley(p, item);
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
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSkyrendSmashHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)
                || !(e.getEntity() instanceof Player)
                || !DamageType.MACE_SMASH.equals(e.getDamageSource().getDamageType())) return;
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.getType() != Material.MACE || !isCustomWeapon(weapon)
                || !hasWeaponName(weapon, "SKYREND")) return;

        // Every successful SKYREND mace smash hit counts toward the chain,
        // whether it came from Sky Dash or a normal mace smash.
        UUID id = attacker.getUniqueId();
        // Preserve Sky Dash's existing cooldown reset when its dash smash connects.
        if (skyrendDashPending.remove(id)) {
            cooldowns.remove(id + ":skyrend-sky-dash");
        }

        // Reset only after the attacker has remained grounded for 5 continuous seconds.
        // 100 server ticks = 5 seconds at 20 TPS. Leaving the ground restarts the timer.
        if (skyrendChainAirborneWatch.add(id)) {
            new BukkitRunnable() {
                private int groundedTicks = 0;

                @Override public void run() {
                    if (!attacker.isOnline() || attacker.isDead()) {
                        skyrendDashHitStreak.remove(id);
                        skyrendChainAirborneWatch.remove(id);
                        cancel();
                        return;
                    }

                    if (attacker.isOnGround()) {
                        groundedTicks++;
                        if (groundedTicks >= 100) {
                            skyrendDashHitStreak.remove(id);
                            skyrendChainAirborneWatch.remove(id);
                            attacker.sendActionBar(Component.text("SKYREND CHAIN RESET"));
                            cancel();
                        }
                    } else {
                        groundedTicks = 0;
                    }
                }
            }.runTaskTimer(this, 1L, 1L);
        }

        int streak = skyrendDashHitStreak.merge(id, 1, Integer::sum);
        attacker.sendActionBar(Component.text("SKYREND CHAIN: " + streak + "/10"));

        if (streak >= 10) {
            skyrendDashHitStreak.put(id, 0);
            skyrendChainBurst(attacker, (Player) e.getEntity());
        }
    }

    // ---- SKYREND OVERDRIVE (10th mace smash) ------------------------------------------------
    // Everyone within 5 blocks of the smashed player is launched about 20 blocks straight up and
    // then slammed back down. 2.0 blocks/tick of upward velocity gives a 20-block apex under vanilla
    // player physics. (The previous value of 5.2 is capped at 3.9 by the network protocol, which
    // meant a ~61 block launch, and it was applied inside the hit event where vanilla knockback
    // overwrote it. It is now applied on the next tick instead.)
    private static final double OVERDRIVE_RADIUS = 5.0;
    private static final double OVERDRIVE_LAUNCH_VELOCITY = 2.0;
    private static final double OVERDRIVE_SLAM_VELOCITY = -3.5;

    private static final class OverdriveVictim {
        final Player player;
        final double startY;
        double lastY;
        int ticks = 0;
        int stalledTicks = 0;
        int slamTicks = 0;
        boolean slamming = false;

        OverdriveVictim(Player player) {
            this.player = player;
            this.startY = player.getLocation().getY();
            this.lastY = this.startY;
        }
    }

    private void skyrendChainBurst(Player attacker, Player smashedTarget) {
        World world = smashedTarget.getWorld();
        Location impact = smashedTarget.getLocation().clone();
        Location center = impact.clone().add(0, 0.8, 0);

        // Choose victims now, while everyone is still where the smash happened.
        List<Player> victims = new ArrayList<>();
        double radiusSquared = OVERDRIVE_RADIUS * OVERDRIVE_RADIUS;
        for (Player candidate : world.getPlayers()) {
            if (candidate == attacker || candidate.isDead()
                    || candidate.getGameMode() == GameMode.SPECTATOR
                    || candidate.getLocation().distanceSquared(impact) > radiusSquared) continue;
            victims.add(candidate);
        }

        // Gameplay first, visuals second: a visual problem must never be able to skip the launch.
        // The launch is deferred one tick so it lands after vanilla's own knockback and the mace
        // smash push for this hit, which would otherwise overwrite the velocity.
        Bukkit.getScheduler().runTask(this, () -> launchSkyrendVictims(world, victims));

        world.spawnParticle(Particle.FLASH, center, 1, 0, 0, 0, 0, Color.fromRGB(215, 240, 255));
        world.spawnParticle(Particle.EXPLOSION, center, 1, 0, 0, 0, 0);
        expandingRing(world, impact, OVERDRIVE_RADIUS, 6, 30, Particle.DUST, SKY_CYAN);
        particleRing(world, impact, 1.6, 14, Particle.DUST, SKY_WHITE, 0.2);
        world.spawnParticle(Particle.CLOUD, center, 24, 1.2, .35, 1.2, .12);
        world.spawnParticle(Particle.ELECTRIC_SPARK, center, 24, 1.5, .6, 1.5, .25);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.65f);
        world.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 2.0f, 0.5f);
        attacker.sendTitle("§d§lSKYREND", "§f§lOVERDRIVE", 0, 35, 10);
        attacker.sendActionBar(Component.text("✦ SKYREND OVERDRIVE ACTIVATED ✦"));
    }

    private void launchSkyrendVictims(World world, List<Player> victims) {
        List<OverdriveVictim> active = new ArrayList<>();
        for (Player target : victims) {
            if (!target.isOnline() || target.isDead() || !target.getWorld().equals(world)) continue;
            skyrendChainLaunched.add(target.getUniqueId());
            target.setFallDistance(0.0f);
            // Straight up with no sideways drift, so the slam brings everyone back to the impact point.
            target.setVelocity(new Vector(0.0, OVERDRIVE_LAUNCH_VELOCITY, 0.0));
            Location feet = target.getLocation();
            particleRing(world, feet, 1.0, 14, Particle.CLOUD, null, 0.1);
            world.spawnParticle(Particle.ELECTRIC_SPARK, feet.clone().add(0, 0.5, 0), 10, .3, .4, .3, .15);
            world.playSound(feet, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, .65f);
            active.add(new OverdriveVictim(target));
        }
        if (active.isEmpty()) return;

        // One task drives every victim: rise, detect the apex, slam, then clean up.
        new BukkitRunnable() {
            @Override public void run() {
                Iterator<OverdriveVictim> iterator = active.iterator();
                while (iterator.hasNext()) {
                    OverdriveVictim victim = iterator.next();
                    Player target = victim.player;
                    UUID targetId = target.getUniqueId();
                    if (!target.isOnline() || target.isDead()) {
                        skyrendChainLaunched.remove(targetId);
                        iterator.remove();
                        continue;
                    }
                    victim.ticks++;
                    Location loc = target.getLocation();
                    World w = loc.getWorld();
                    double y = loc.getY();

                    if (!victim.slamming) {
                        if (y - victim.lastY <= 0.02) victim.stalledTicks++;
                        else victim.stalledTicks = 0;
                        // Apex = climbed at least 3 blocks and stopped rising for two ticks
                        // (also catches ceilings). 60 ticks is a hard safety timeout.
                        boolean peaked = y - victim.startY >= 3.0 && victim.stalledTicks >= 2;
                        if (peaked || victim.ticks >= 60) {
                            victim.slamming = true;
                            target.setVelocity(new Vector(0.0, OVERDRIVE_SLAM_VELOCITY, 0.0));
                            Location mid = loc.clone().add(0, 1, 0);
                            particleRing(w, mid, 1.4, 16, Particle.DUST, SKY_WHITE, 0.0);
                            w.spawnParticle(Particle.END_ROD, mid, 8, .25, .35, .25, .06);
                            w.playSound(loc, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, .55f);
                        } else {
                            w.spawnParticle(Particle.CLOUD, loc, 2, .2, .1, .2, .01);
                            w.spawnParticle(Particle.DUST, loc.clone().add(0, .9, 0), 2, .25, .4, .25, 0, SKY_CYAN);
                            w.spawnParticle(Particle.ELECTRIC_SPARK, loc.clone().add(0, 1, 0), 1, .2, .3, .2, .05);
                        }
                    } else {
                        victim.slamTicks++;
                        // Streak above the falling player so the slam reads as a downward strike.
                        for (int i = 1; i <= 3; i++) {
                            w.spawnParticle(Particle.CLOUD, loc.clone().add(0, 1 + i * 0.9, 0), 1, .12, .1, .12, .005);
                        }
                        w.spawnParticle(Particle.DUST, loc.clone().add(0, 1, 0), 2, .2, .5, .2, 0, SKY_WHITE);

                        boolean landed = victim.slamTicks >= 3 && target.isOnGround();
                        if (landed || victim.slamTicks >= 80) {
                            if (landed) {
                                expandingRing(w, loc, 3.0, 4, 18, Particle.DUST, SKY_WHITE);
                                w.spawnParticle(Particle.EXPLOSION, loc, 1, 0, 0, 0, 0);
                                Material below = loc.clone().subtract(0, 0.2, 0).getBlock().getType();
                                if (below.isSolid()) {
                                    w.spawnParticle(Particle.BLOCK, loc, 14, .8, .1, .8, 0.05, below.createBlockData());
                                }
                                w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, .8f);
                            }
                            // Keep the heavy fall-damage flag alive a few ticks past landing so the
                            // fall event can consume it, then always clear it. This also stops a
                            // landing in water (no fall event) from leaving the flag set forever.
                            Bukkit.getScheduler().runTaskLater(PvpLivesPlugin.this,
                                    () -> skyrendChainLaunched.remove(targetId), 10L);
                            iterator.remove();
                            continue;
                        }
                    }
                    victim.lastY = y;
                }
                if (active.isEmpty()) cancel();
            }
        }.runTaskTimer(this, 1L, 1L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSkyrendFallDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        // Chain-launched players take guaranteed heavy fall damage, bypassing both protections.
        if (skyrendChainLaunched.remove(player.getUniqueId())) {
            e.setCancelled(false);
            e.setDamage(Math.max(e.getDamage(), 40.0));
            return;
        }
        if (hasSkyfallBoots(player)) {
            // Prevent fall damage; the smash is handled on landing, even for tiny drops.
            e.setCancelled(true);
            player.setFallDistance(0.0f);
            return;
        }
        if (!skyrendFallDamageEnabled || !hasSkyrendAnywhere(player)) return;

        e.setCancelled(true);
        player.setFallDistance(0.0f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreatorsBootsMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        UUID id = player.getUniqueId();
        if (!hasSkyfallBoots(player) || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            creatorsBootsAirborne.remove(id);
            creatorsBootsPeakY.remove(id);
            return;
        }
        if (!player.isOnGround()) {
            creatorsBootsAirborne.add(id);
            double y = player.getLocation().getY();
            creatorsBootsPeakY.merge(id, y, Math::max);
            return;
        }
        if (!creatorsBootsAirborne.remove(id)) return;
        double peakY = creatorsBootsPeakY.getOrDefault(id, player.getLocation().getY());
        creatorsBootsPeakY.remove(id);
        double landingY = e.getTo() != null ? e.getTo().getY() : player.getLocation().getY();
        boolean highFall = peakY - landingY >= 5.0;
        if (!highFall) return;
        Bukkit.getScheduler().runTask(this, () -> {
            if (player.isOnline() && hasSkyfallBoots(player) && player.isOnGround()) {
                player.setFallDistance(0.0f);
                skyfallGroundSmash(player);
            }
        });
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
        }
    }

    private void activateDoomcleaver(Player player) {
        if (!ready(player, "doomcleaver-damage-return", doomcleaverCooldownSeconds)) return;
        UUID id = player.getUniqueId();
        doomcleaverStoredDamage.put(id, 0.0);
        doomcleaverDamageWindowEnd.put(id, System.currentTimeMillis() + doomcleaverWindowSeconds * 1000L);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, .8f, .75f);
        World cleaverWorld = player.getWorld();
        Location cleaverBase = player.getLocation();
        // Ember spiral climbing around the wielder, a ring at their feet and a few flames.
        helix(cleaverWorld, cleaverBase, 0.8, 2.1, 18, 2.0, Particle.DUST, EMBER_RED);
        particleRing(cleaverWorld, cleaverBase, 0.9, 12, Particle.DUST, EMBER_RED, 0.1);
        cleaverWorld.spawnParticle(Particle.FLAME, cleaverBase.clone().add(0, 0.2, 0), 6, .4, .1, .4, .02);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (doomcleaverDamageWindowEnd.getOrDefault(id, 0L) <= System.currentTimeMillis()) {
                doomcleaverDamageWindowEnd.remove(id);
                doomcleaverStoredDamage.remove(id);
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
                    World reflectWorld = target.getWorld();
                    Location reflectAt = target.getLocation().add(0, 1, 0);
                    reflectWorld.spawnParticle(Particle.SWEEP_ATTACK, reflectAt, 1, 0, 0, 0, 0);
                    particleRing(reflectWorld, reflectAt, 0.7, 10, Particle.DUST, EMBER_RED, 0.0);
                    reflectWorld.spawnParticle(Particle.CRIT, reflectAt, 6, .2, .3, .2, .05);
                    reflectWorld.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, .65f);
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
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0f, 0.55f);
            Location frozenAt = target.getLocation();
            particleRing(target.getWorld(), frozenAt, 0.9, 14, Particle.DUST, ICE_BLUE, 0.1);
            helix(target.getWorld(), frozenAt, 0.6, 2.0, 14, 1.5, Particle.DUST, ICE_BLUE);
            target.getWorld().spawnParticle(Particle.SNOWFLAKE,
                    frozenAt.clone().add(0, 1, 0), 10, .22, .45, .22, .01);
        }
    }

    private void freezePlayer(Player target) {
        UUID id = target.getUniqueId();
        if (frozenPlayers.containsKey(id)) return;
        frozenPlayers.put(id, target.getLocation().clone());
        // Do not alter walk speed or movement attributes: those can remain stuck
        // if another plugin changes them during the freeze.
        target.setVelocity(new Vector(0, 0, 0));
        // Light frost aura so everyone can see who is frozen (stops when the freeze ends).
        new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                elapsed += 4;
                if (!target.isOnline() || !frozenPlayers.containsKey(id) || elapsed > 200) {
                    cancel();
                    return;
                }
                Location aura = target.getLocation().add(0, 1, 0);
                target.getWorld().spawnParticle(Particle.SNOWFLAKE, aura, 3, .35, .6, .35, .01);
                target.getWorld().spawnParticle(Particle.DUST, aura, 2, .3, .7, .3, 0, ICE_BLUE);
            }
        }.runTaskTimer(this, 4L, 4L);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            frozenPlayers.remove(id);
            if (target.isOnline()) {
                target.setVelocity(new Vector(0, 0, 0));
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
        World shieldWorld = p.getWorld();
        Location shieldBase = p.getLocation();
        shieldWorld.spawnParticle(Particle.TOTEM_OF_UNDYING, shieldBase.clone().add(0, 1, 0), 10, .24, .45, .24, .035);
        expandingRing(shieldWorld, shieldBase, 2.5, 4, 16, Particle.DUST, GOLD);
        helix(shieldWorld, shieldBase, 0.9, 2.2, 16, 2.0, Particle.END_ROD, null);
        // A slow golden ring climbs the wielder for as long as Last Stand lasts (20s).
        new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                if (!p.isOnline() || p.isDead() || elapsed >= 400) {
                    cancel();
                    return;
                }
                double rise = ((elapsed % 40) / 40.0) * 1.8;
                particleRing(p.getWorld(), p.getLocation(), 0.9, 8, Particle.DUST, GOLD, 0.05 + rise);
                elapsed += 10;
            }
        }.runTaskTimer(this, 10L, 10L);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) p.setInvulnerable(false);
        }, 400L);
    }

    // ---------------------------------------------------------------------------------
    // Particle helpers. Effects are drawn as exact shapes (count 1, no random spread) so they
    // look clean and stay cheap for both the server and the clients.
    // ---------------------------------------------------------------------------------
    private static final Particle.DustOptions SKY_WHITE = new Particle.DustOptions(Color.fromRGB(235, 248, 255), 1.0f);
    private static final Particle.DustOptions SKY_CYAN = new Particle.DustOptions(Color.fromRGB(120, 220, 255), 1.1f);
    private static final Particle.DustOptions VOID_PURPLE = new Particle.DustOptions(Color.fromRGB(150, 60, 255), 1.1f);
    private static final Particle.DustOptions VOID_DARK = new Particle.DustOptions(Color.fromRGB(70, 15, 120), 1.3f);
    private static final Particle.DustOptions EMBER_RED = new Particle.DustOptions(Color.fromRGB(255, 80, 40), 1.1f);
    private static final Particle.DustOptions ICE_BLUE = new Particle.DustOptions(Color.fromRGB(170, 235, 255), 1.0f);
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 215, 90), 1.0f);
    private static final Particle.DustOptions STORM_BLUE = new Particle.DustOptions(Color.fromRGB(120, 175, 255), 1.0f);
    private static final Particle.DustOptions RIFT_PURPLE = new Particle.DustOptions(Color.fromRGB(145, 45, 255), 1.15f);
    private static final Particle.DustOptions CHAIN_GRAY = new Particle.DustOptions(Color.fromRGB(195, 195, 210), 0.8f);

    private void spawnPoint(World world, Particle particle, double x, double y, double z, Object data) {
        Location at = new Location(world, x, y, z);
        if (data == null) world.spawnParticle(particle, at, 1, 0, 0, 0, 0);
        else world.spawnParticle(particle, at, 1, 0, 0, 0, 0, data);
    }

    /** Flat horizontal ring of evenly spaced particles. */
    private void particleRing(World world, Location center, double radius, int points,
                              Particle particle, Object data, double yOffset) {
        for (int i = 0; i < points; i++) {
            double a = (Math.PI * 2.0 * i) / points;
            spawnPoint(world, particle, center.getX() + Math.cos(a) * radius,
                    center.getY() + yOffset, center.getZ() + Math.sin(a) * radius, data);
        }
    }

    /** Ring that faces along {@code normal} (for dashes, volleys and other directional bursts). */
    private void ringFacing(World world, Location center, Vector normal, double radius, int points,
                            Particle particle, Object data) {
        Vector n = normal.clone();
        if (n.lengthSquared() < 0.0001) return;
        n.normalize();
        Vector ref = Math.abs(n.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector u = n.clone().crossProduct(ref).normalize();
        Vector v = n.clone().crossProduct(u).normalize();
        for (int i = 0; i < points; i++) {
            double a = (Math.PI * 2.0 * i) / points;
            double c = Math.cos(a) * radius;
            double s = Math.sin(a) * radius;
            spawnPoint(world, particle,
                    center.getX() + u.getX() * c + v.getX() * s,
                    center.getY() + u.getY() * c + v.getY() * s,
                    center.getZ() + u.getZ() * c + v.getZ() * s, data);
        }
    }

    /** Rising spiral starting at {@code base}. */
    private void helix(World world, Location base, double radius, double height, int points,
                       double turns, Particle particle, Object data) {
        for (int i = 0; i < points; i++) {
            double f = (double) i / Math.max(1, points - 1);
            double a = f * turns * Math.PI * 2.0;
            spawnPoint(world, particle, base.getX() + Math.cos(a) * radius,
                    base.getY() + f * height, base.getZ() + Math.sin(a) * radius, data);
        }
    }

    /** Straight line of particles, capped so long lines never get expensive. */
    private void particleLine(World world, Location from, Location to, int maxPoints,
                              Particle particle, Object data) {
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 0.1) return;
        int segments = (int) Math.max(2, Math.min(maxPoints, Math.ceil(length / 0.6)));
        Vector step = delta.multiply(1.0 / segments);
        double x = from.getX(), y = from.getY(), z = from.getZ();
        for (int i = 0; i <= segments; i++) {
            spawnPoint(world, particle, x, y, z, data);
            x += step.getX();
            y += step.getY();
            z += step.getZ();
        }
    }

    /** Shockwave ring that grows to {@code maxRadius} over {@code steps} ticks. */
    private void expandingRing(World world, Location center, double maxRadius, int steps, int points,
                               Particle particle, Object data) {
        final Location c = center.clone();
        new BukkitRunnable() {
            int step = 1;
            @Override public void run() {
                particleRing(world, c, maxRadius * step / steps, points, particle, data, 0.15);
                if (++step > steps) cancel();
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    /** Jagged electric arc between two points. */
    private void lightningArc(World world, Location from, Location to) {
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 0.1) return;
        int segments = (int) Math.max(3, Math.min(20, Math.ceil(length / 0.8)));
        Vector step = delta.multiply(1.0 / segments);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double x = from.getX(), y = from.getY(), z = from.getZ();
        for (int i = 0; i <= segments; i++) {
            double jitter = (i == 0 || i == segments) ? 0.0 : 0.45;
            double jx = x + (random.nextDouble() - 0.5) * jitter;
            double jy = y + (random.nextDouble() - 0.5) * jitter;
            double jz = z + (random.nextDouble() - 0.5) * jitter;
            spawnPoint(world, Particle.ELECTRIC_SPARK, jx, jy, jz, null);
            spawnPoint(world, Particle.DUST, jx, jy, jz, STORM_BLUE);
            x += step.getX();
            y += step.getY();
            z += step.getZ();
        }
    }

    /** Compact orbiting-shell visual for the Voidbreaker's void orb. */
    private void voidOrbVisual(World world, Location center, int tick) {
        double pulse = 0.85 + 0.1 * Math.sin(tick * 0.2);
        double spin = tick * 0.3;
        for (int i = 0; i < 6; i++) {
            double a = spin + (Math.PI * 2.0 * i) / 6.0;
            double b = -spin + (Math.PI * 2.0 * i) / 6.0;
            // Two counter-rotating, tilted rings read as a clean orbiting shell around the core.
            spawnPoint(world, Particle.DUST, center.getX() + Math.cos(a) * pulse,
                    center.getY() + Math.sin(a) * pulse * 0.45, center.getZ() + Math.sin(a) * pulse, VOID_PURPLE);
            spawnPoint(world, Particle.DUST, center.getX() + Math.cos(b) * pulse,
                    center.getY() + Math.sin(b) * pulse * 0.8, center.getZ() + Math.sin(b) * pulse * 0.3, VOID_DARK);
        }
        world.spawnParticle(Particle.SQUID_INK, center, 2, .10, .10, .10, .004);
        if (tick % 2 == 0) world.spawnParticle(Particle.PORTAL, center, 4, .30, .30, .30, .15);
        if (tick % 4 == 0) world.spawnParticle(Particle.SMOKE, center, 3, .20, .20, .20, .004);
    }

    /** Arrival / departure burst used by the Creator leggings blink. */
    private void blinkBurst(World world, Location feet) {
        particleRing(world, feet, 0.7, 12, Particle.PORTAL, null, 0.1);
        helix(world, feet, 0.5, 2.0, 12, 1.5, Particle.REVERSE_PORTAL, null);
        world.spawnParticle(Particle.END_ROD, feet.clone().add(0, 1, 0), 6, .25, .5, .25, .03);
    }

    private boolean ready(Player p, String ability, int seconds) {
        String key = p.getUniqueId() + ":" + ability;
        long now = System.currentTimeMillis();
        long until = cooldowns.getOrDefault(key, 0L);
        if (until > now) {
            long remainingSeconds = (until - now + 999L) / 1000L;
            p.sendActionBar(Component.text(ChatColor.RED + "Ability cooldown: "
                    + remainingSeconds + "s"));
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

    private boolean hasSkyrendAnywhere(Player player) {
        if (hasSkyfallBoots(player)) return true;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.MACE && isCustomWeapon(item)
                    && hasWeaponName(item, "SKYREND")
                    && item.getItemMeta().getPersistentDataContainer()
                            .has(dashMaceKey, PersistentDataType.BYTE)) return true;
        }
        return false;
    }

    private boolean isSkyfallPiece(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(skyfallArmorKey, PersistentDataType.STRING);
    }

    private boolean hasSkyfallBoots(Player player) {
        return isSkyfallPiece(player.getInventory().getBoots())
                && "boots".equals(player.getInventory().getBoots().getItemMeta()
                        .getPersistentDataContainer().get(skyfallArmorKey, PersistentDataType.STRING));
    }

    private ItemStack createSkyfallPiece(Material material, String piece, String passive) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA + "✦ " + ChatColor.WHITE + "CREATORS " + piece + ChatColor.AQUA + " ✦");
        meta.setUnbreakable(true);

        // Bind each Creator armor piece to its own 1.21.11 equipment asset.
        // Resource-pack files belong at assets/listsmp/equipment/<piece>.json.
        EquippableComponent equippable = meta.getEquippable();
        equippable.setSlot(switch (piece.toLowerCase(Locale.ROOT)) {
            case "helmet" -> EquipmentSlot.HEAD;
            case "chestplate" -> EquipmentSlot.CHEST;
            case "leggings" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> throw new IllegalArgumentException("Unknown Creator armor piece: " + piece);
        });
        equippable.setModel(new NamespacedKey("listsmp", "creators_" + piece.toLowerCase(Locale.ROOT)));
        meta.setEquippable(equippable);

        if (meta instanceof ArmorMeta armorMeta) {
            TrimPattern pattern = switch (piece) {
                case "helmet" -> TrimPattern.SILENCE;
                case "chestplate" -> TrimPattern.DUNE;
                case "leggings" -> TrimPattern.SILENCE;
                case "boots" -> TrimPattern.BOLT;
                default -> TrimPattern.SENTRY;
            };
            armorMeta.setTrim(new ArmorTrim(TrimMaterial.NETHERITE, pattern));
        }
        meta.addEnchant(Enchantment.PROTECTION, 5, true);
        List<String> enchantmentLore = new ArrayList<>();
        enchantmentLore.add(ChatColor.GRAY + "Protection V");
        switch (piece.toLowerCase(Locale.ROOT)) {
            case "helmet" -> {
                meta.addEnchant(Enchantment.RESPIRATION, 3, true);
                meta.addEnchant(Enchantment.AQUA_AFFINITY, 1, true);
                enchantmentLore.add(ChatColor.GRAY + "Respiration III");
                enchantmentLore.add(ChatColor.GRAY + "Aqua Affinity I");
            }
            case "leggings" -> {
                meta.addEnchant(Enchantment.SWIFT_SNEAK, 3, true);
                enchantmentLore.add(ChatColor.GRAY + "Swift Sneak III");
            }
            case "boots" -> {
                meta.addEnchant(Enchantment.FEATHER_FALLING, 4, true);
                meta.addEnchant(Enchantment.DEPTH_STRIDER, 3, true);
                meta.addEnchant(Enchantment.SOUL_SPEED, 3, true);
                enchantmentLore.add(ChatColor.GRAY + "Feather Falling IV");
                enchantmentLore.add(ChatColor.GRAY + "Depth Strider III");
                enchantmentLore.add(ChatColor.GRAY + "Soul Speed III");
            }
            default -> { }
        }
        meta.getPersistentDataContainer().set(skyfallArmorKey, PersistentDataType.STRING, piece.toLowerCase(Locale.ROOT));
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━");
        lore.add(ChatColor.AQUA + "✧ Passive: " + ChatColor.WHITE + passive);
        lore.addAll(enchantmentLore);
        lore.add(ChatColor.GRAY + "Unbreakable");
        lore.add(ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━━━");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void giveSkyfallArmor(Player player) {
        ItemStack[] set = {
                createSkyfallPiece(Material.DIAMOND_HELMET, "helmet",
                        "Phantom Veil: double-tap Shift to become truly invisible for 8 seconds (30s cooldown)"),
                createSkyfallPiece(Material.DIAMOND_CHESTPLATE, "chestplate",
                        "Second Wind: landing a hit restores half a heart"),
                createSkyfallPiece(Material.DIAMOND_LEGGINGS, "leggings",
                        "Blink Step: right-click to teleport up to 12 blocks forward without passing through walls (12s cooldown)"),
                createSkyfallPiece(Material.DIAMOND_BOOTS, "boots",
                        "Double Jump + Ground Smash after falls of 5+ blocks (12 hearts) + no fall damage")
        };
        for (ItemStack piece : set) {
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(piece);
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        player.sendMessage(ChatColor.AQUA + "✦ Skyfall Armor set given.");
    }

    // CREATORS HELMET: two sneak + right-click inputs activate Phantom Veil.
    private void activateCreatorsPhantomVeil(Player wearer, long now) {
        UUID id = wearer.getUniqueId();
        if (creatorsHelmetCooldown.getOrDefault(id, 0L) > now) return;
        creatorsHelmetCooldown.put(id, now + 30000L);
        creatorsVeilActive.put(id, now + 8000L);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer != wearer) viewer.hidePlayer(this, wearer);
        }
        Location point = wearer.getLocation().add(0, 1, 0);
        wearer.getWorld().playSound(point, Sound.ENTITY_ENDERMAN_AMBIENT, .8f, 1.6f);
        World veilWorld = wearer.getWorld();
        helix(veilWorld, wearer.getLocation(), 0.7, 2.0, 18, 2.0, Particle.PORTAL, null);
        particleRing(veilWorld, wearer.getLocation(), 0.8, 12, Particle.REVERSE_PORTAL, null, 0.1);
        veilWorld.spawnParticle(Particle.PORTAL, point, 14, .4, .6, .4, .2);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            creatorsVeilActive.remove(id);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer != wearer) viewer.showPlayer(this, wearer);
            }
            if (wearer.isOnline()) {
                Location end = wearer.getLocation().add(0, 1, 0);
                helix(wearer.getWorld(), wearer.getLocation(), 0.6, 2.0, 14, 1.5, Particle.REVERSE_PORTAL, null);
                particleRing(wearer.getWorld(), wearer.getLocation(), 0.8, 10, Particle.PORTAL, null, 0.1);
                wearer.getWorld().playSound(end, Sound.ENTITY_ENDERMAN_TELEPORT, .7f, 1.4f);
            }
        }, 160L);
    }

    // Keep players who join during an active Phantom Veil from seeing its wearer.
    @EventHandler
    public void onJoinDuringPhantomVeil(PlayerJoinEvent e) {
        Player joining = e.getPlayer();
        long now = System.currentTimeMillis();
        for (Player hidden : Bukkit.getOnlinePlayers()) {
            if (hidden == joining) continue;
            if (creatorsVeilActive.getOrDefault(hidden.getUniqueId(), 0L) > now) {
                joining.hidePlayer(this, hidden);
            }
        }
    }

    // CREATORS armor shift controls: helmet requires two quick shifts; leggings one shift.
    @EventHandler
    public void onCreatorsArmorShift(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player player = e.getPlayer();
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();

        if (isCreatorsArmor(player.getInventory().getHelmet(), "helmet")) {
            long previous = creatorsHelmetLastSneakClick.getOrDefault(id, 0L);
            if (now - previous <= 650L) {
                creatorsHelmetLastSneakClick.remove(id);
                activateCreatorsPhantomVeil(player, now);
            } else {
                creatorsHelmetLastSneakClick.put(id, now);
            }
        } else {
            creatorsHelmetLastSneakClick.remove(id);
        }

        if (isCreatorsArmor(player.getInventory().getLeggings(), "leggings")) {
            blinkCreatorsLeggings(player, now);
        }
    }

    // CREATORS CHESTPLATE: successful hits on players restore half a heart.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatorsChestplateSecondWind(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)
                || !(e.getEntity() instanceof Player)
                || !isCreatorsArmor(attacker.getInventory().getChestplate(), "chestplate")
                || e.getFinalDamage() <= 0.0) return;
        Bukkit.getScheduler().runTask(this, () -> {
            if (!attacker.isOnline() || attacker.isDead()
                    || !isCreatorsArmor(attacker.getInventory().getChestplate(), "chestplate")) return;
            double maxHealth = attacker.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
            attacker.setHealth(Math.min(maxHealth, attacker.getHealth() + 1.0));
            Location point = attacker.getLocation().add(0, 1, 0);
            attacker.getWorld().spawnParticle(Particle.HEART, point, 2, .25, .3, .25, .01);
            attacker.getWorld().playSound(point, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .6f, 1.7f);
        });
    }

    private void blinkCreatorsLeggings(Player player, long now) {
        if (creatorsLeggingsCooldown.getOrDefault(player.getUniqueId(), 0L) > now) return;

        Vector direction = player.getLocation().getDirection().setY(0);
        if (direction.lengthSquared() < .001) return;
        direction.normalize();
        Location origin = player.getLocation().clone();
        Location rayStart = origin.clone().add(0, 1.0, 0);
        Location destination = null;
        for (int distance = 12; distance >= 1; distance--) {
            Location candidate = origin.clone().add(direction.clone().multiply(distance));
            candidate.setYaw(origin.getYaw());
            candidate.setPitch(origin.getPitch());
            boolean blocked = player.getWorld().rayTraceBlocks(
                    origin.clone().add(0, .15, 0), direction, distance,
                    org.bukkit.FluidCollisionMode.NEVER, true) != null
                    || player.getWorld().rayTraceBlocks(
                    origin.clone().add(0, 1.0, 0), direction, distance,
                    org.bukkit.FluidCollisionMode.NEVER, true) != null
                    || player.getWorld().rayTraceBlocks(
                    origin.clone().add(0, 1.75, 0), direction, distance,
                    org.bukkit.FluidCollisionMode.NEVER, true) != null;
            if (!blocked && candidate.getBlock().isPassable()
                    && candidate.clone().add(0, 1, 0).getBlock().isPassable()
                    && candidate.clone().subtract(0, 1, 0).getBlock().getType().isSolid()) {
                destination = candidate;
                break;
            }
        }
        if (destination == null) return;

        creatorsLeggingsCooldown.put(player.getUniqueId(), now + 12000L);
        player.teleport(destination);
        player.setFallDistance(0.0f);
        player.getWorld().playSound(origin, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, .8f);
        player.getWorld().playSound(destination, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .9f, 1.8f);
        player.getWorld().playSound(destination, Sound.BLOCK_BEACON_ACTIVATE, .5f, 1.6f);
        World blinkWorld = player.getWorld();
        blinkBurst(blinkWorld, origin);
        blinkBurst(blinkWorld, destination);
        // A faint trail along the blink path ties the two bursts together.
        Location trailFrom = origin.clone().add(0, 1, 0);
        Location trailTo = destination.clone().add(0, 1, 0);
        particleLine(blinkWorld, trailFrom, trailTo, 14, Particle.END_ROD, null);
        particleLine(blinkWorld, trailFrom, trailTo, 7, Particle.REVERSE_PORTAL, null);
    }

    private boolean isCreatorsArmor(ItemStack item, String piece) {
        return isSkyfallPiece(item) && piece.equals(item.getItemMeta()
                .getPersistentDataContainer().get(skyfallArmorKey, PersistentDataType.STRING));
    }

    private void skyfallGroundSmash(Player player) {
        World world = player.getWorld();
        Location center = player.getLocation().clone();
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, .9f, .75f);
        world.playSound(center, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, .8f, .65f);
        // Shockwave out to the full 5 block hit radius, plus debris from the block actually underfoot.
        expandingRing(world, center, 5.0, 4, 22, Particle.CLOUD, null);
        particleRing(world, center, 1.2, 12, Particle.CRIT, null, 0.2);
        Material underfoot = center.clone().subtract(0, 0.2, 0).getBlock().getType();
        world.spawnParticle(Particle.BLOCK, center.clone().add(0, .1, 0), 14, 1.0, .08, 1.0,
                underfoot.isSolid() ? underfoot.createBlockData() : Bukkit.createBlockData(Material.STONE));
        for (Entity entity : world.getNearbyEntities(center, 5, 2.5, 5)) {
            if (!(entity instanceof Player target) || target == player || target.isDead()) continue;
            if (target.getLocation().distanceSquared(center) > 25.0) continue;
            target.damage(24.0, player);
            Vector knockback = target.getLocation().toVector().subtract(center.toVector());
            if (knockback.lengthSquared() < .01) knockback = new Vector(0, 0, 1);
            target.setVelocity(knockback.normalize().multiply(.75).setY(.38));
        }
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

                    // Crescent blade: the middle leads and the tips sweep back, so the slash
                    // reads as one clean curved edge instead of a flat row of sprites.
                    for (int arc = -4; arc <= 4; arc++) {
                        double t = arc / 4.0;
                        spawnPoint(world, Particle.DUST,
                                point.getX() + side.getX() * t * 1.05 - direction.getX() * t * t * 0.45,
                                point.getY() - direction.getY() * t * t * 0.45,
                                point.getZ() + side.getZ() * t * 1.05 - direction.getZ() * t * t * 0.45,
                                Math.abs(arc) >= 3 ? VOID_DARK : VOID_PURPLE);
                    }
                    world.spawnParticle(Particle.END_ROD, point, 1, .02, .02, .02, 0);
                    world.spawnParticle(Particle.CRIT, point, 1, .04, .04, .04, .01);
                    if (travelTicks % 3 == 1) world.spawnParticle(Particle.SWEEP_ATTACK, point, 1, 0, 0, 0, 0);

                    for (Entity entity : world.getNearbyEntities(point, .85, .9, .85)) {
                        if (!(entity instanceof Player target) || target == p || target.isDead()) continue;
                        // Route ability damage through Bukkit's damage pipeline so Totems of Undying can activate.
                        // Five hearts of normal ability damage; Totems can still activate.
                        target.setNoDamageTicks(0);
                        target.setLastDamage(0.0);
                        target.damage(10.0, p);
                        target.setVelocity(target.getVelocity().add(direction.clone().multiply(.55)).setY(.12));
                        world.spawnParticle(Particle.SWEEP_ATTACK, target.getLocation().add(0, 1, 0),
                                1, 0, 0, 0, 0);
                        particleRing(world, target.getLocation().add(0, 1, 0), 0.8, 10,
                                Particle.DUST, VOID_PURPLE, 0.0);
                        world.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0),
                                6, .2, .3, .2, .05);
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

        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, .9f, .55f);
        world.spawnParticle(Particle.SQUID_INK, center.clone().add(0, 1, 0),
                24, .8, .65, .8, .025);
        expandingRing(world, center, 8.0, 8, 32, Particle.DUST, VOID_DARK);

        new BukkitRunnable() {
            int tick = 0;
            int blockIndex = 0;
            final List<BlockDisplay> flyingBlocks = new ArrayList<>();
            final Location orbCenter = center.clone().add(0, 1.0, 0);

            @Override public void run() {
                if (!p.isOnline() || !p.getWorld().equals(world)) {
                    for (BlockDisplay display : flyingBlocks) if (display.isValid()) display.remove();
                    // Targets keep normal gravity throughout the pull.
                    cancel();
                    return;
                }

                // Pull players inward gradually, then keep them evenly spaced around the orb.
                // Each player gets a different orbit angle so nobody is teleported into a pile.
                if (tick < 400) {
                    for (int playerIndex = 0; playerIndex < caught.size(); playerIndex++) {
                        Player target = caught.get(playerIndex);
                        if (!target.isOnline() || target.isDead() || !target.getWorld().equals(world)) continue;
                        // Pull only horizontally. Vanilla gravity and vertical motion remain untouched.
                        Vector towardOrb = orbCenter.toVector().subtract(target.getLocation().toVector());
                        towardOrb.setY(0);
                        if (towardOrb.lengthSquared() > 0.25) {
                            Vector horizontalPull = towardOrb.normalize()
                                    .multiply(Math.min(0.42, 0.12 + tick * 0.0025));
                            Vector current = target.getVelocity();
                            target.setVelocity(new Vector(horizontalPull.getX(),
                                    current.getY(), horizontalPull.getZ()));
                        }
                        if (tick % 3 == 0) {
                            world.spawnParticle(Particle.SQUID_INK,
                                    target.getLocation().add(0, .7, 0), 1, .06, .10, .06, 0);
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
                    world.spawnParticle(Particle.BLOCK, blockCenter, 5, .16, .16, .16, .045, data);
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

                voidOrbVisual(world, orbCenter, tick);
                tick++;

                if (tick >= 400 && blockIndex >= blocks.size() && flyingBlocks.isEmpty()) {
                    // Targets keep normal gravity throughout the pull.
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void skyrendRepulse(Player player) {
        if (!ready(player, "skyrend-repulse", 12)) return;

        Location center = player.getLocation().clone().add(0, 0.8, 0);
        World world = player.getWorld();
        world.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.5f, 0.65f);
        world.playSound(center, Sound.ENTITY_BREEZE_SHOOT, 1.0f, 0.8f);
        world.spawnParticle(Particle.GUST, center, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.CLOUD, center, 18, .6, .4, .6, .1);
        // Two shockwave rings sweeping out to the full 12 block push radius.
        expandingRing(world, player.getLocation(), 12.0, 5, 24, Particle.CLOUD, null);
        expandingRing(world, player.getLocation(), 12.0, 5, 12, Particle.ELECTRIC_SPARK, null);

        // Shift + right-click releases a radial wind burst that pushes nearby
        // players away from SKYREND's wielder without affecting the wielder.
        for (Player target : world.getPlayers()) {
            if (target == player || target.isDead()
                    || target.getLocation().distanceSquared(center) > 144.0) continue;

            Vector push = target.getLocation().toVector().subtract(center.toVector());
            push.setY(0);
            if (push.lengthSquared() < 0.0001) {
                push = player.getLocation().getDirection().clone().multiply(-1);
                push.setY(0);
            }
            if (push.lengthSquared() < 0.0001) push = new Vector(0, 0, 1);
            push.normalize().multiply(3.2).setY(.65);
            target.setVelocity(push);
            target.getWorld().spawnParticle(Particle.CLOUD,
                    target.getLocation().add(0, .8, 0), 6, .25, .3, .25, .06);
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,
                    target.getLocation().add(0, .9, 0), 4, .2, .3, .2, .08);
        }
        player.sendActionBar(Component.text("✦ SKYREND REPULSE ✦"));
    }

    private void skyDash(Player p, ItemStack item) {
        if (!item.getItemMeta().getPersistentDataContainer().has(dashMaceKey, PersistentDataType.BYTE)) {
            p.sendMessage(ChatColor.GRAY + "This mace has no dash enchantment.");
            return;
        }
        if (!ready(p, "skyrend-sky-dash", 10)) return;
        // A sharp, short Puff-Gem-style burst along the exact 3D look direction.
        Vector direction = p.getEyeLocation().getDirection().normalize();
        Vector velocity = p.getVelocity().multiply(0.18).add(direction.multiply(2.35));
        p.setVelocity(velocity);
        p.setFallDistance(0);
        UUID dashId = p.getUniqueId();
        skyrendDashPending.add(dashId);
        // If the player lands without a MACE_SMASH hit, leave the 10-second cooldown intact.
        new BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (!p.isOnline()) {
                    skyrendDashPending.remove(dashId);
                    skyrendDashHitStreak.remove(dashId);
                    cancel();
                    return;
                }
                if (!skyrendDashPending.contains(dashId)) {
                    cancel();
                    return;
                }
                // Short wind trail while the dash is in flight.
                if (ticks < 8) {
                    Location trailAt = p.getLocation().add(0, 0.9, 0);
                    p.getWorld().spawnParticle(Particle.CLOUD, trailAt, 2, .15, .15, .15, .01);
                    p.getWorld().spawnParticle(Particle.DUST, trailAt, 2, .15, .2, .15, 0, SKY_CYAN);
                }
                if (ticks++ >= 60 || (ticks > 2 && p.isOnGround())) {
                    // Landing without a smash ends the chain; the normal dash cooldown remains.
                    skyrendDashPending.remove(dashId);
                    skyrendDashHitStreak.remove(dashId);
                    cancel();
                }
            }
        }.runTaskTimer(this, 1L, 1L);
        Location puff = p.getLocation().clone().add(0, 0.65, 0);
        Vector trail = direction.clone().multiply(-0.55);
        p.getWorld().playSound(puff, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.15f);
        p.getWorld().playSound(puff, Sound.ENTITY_BREEZE_SHOOT, .75f, 1.45f);
        World dashWorld = p.getWorld();
        // Wind ring facing the dash direction, a smaller ring behind it, and a few sparks.
        ringFacing(dashWorld, puff.clone().add(direction.clone().multiply(0.6)), direction, 0.9, 12,
                Particle.CLOUD, null);
        ringFacing(dashWorld, puff.clone().add(trail), direction, 0.55, 8, Particle.DUST, SKY_WHITE);
        dashWorld.spawnParticle(Particle.ELECTRIC_SPARK, puff, 6, .15, .2, .15, .06);
        dashWorld.spawnParticle(Particle.GUST, puff, 1, 0, 0, 0, 0);
    }

    private void throwRiftbornVolley(Player player, ItemStack disc) {
        if (!ready(player, "riftborn-shuriken-volley", 15)) return;

        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        Vector right = direction.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vector(1, 0, 0);
        right.normalize();
        Vector up = right.clone().crossProduct(direction).normalize();

        // Ten parallel copies leave from a tight fan around the player's hand.
        ItemStack projectileItem = disc.clone();
        projectileItem.setAmount(1);
        List<Snowball> volley = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double angle = (Math.PI * 2.0 * i) / 10.0;
            Vector offset = right.clone().multiply(Math.cos(angle) * 0.38)
                    .add(up.clone().multiply(Math.sin(angle) * 0.38));
            Location launch = eye.clone().add(offset);
            Snowball shuriken = player.getWorld().spawn(launch, Snowball.class);
            shuriken.setShooter(player);
            shuriken.setItem(projectileItem.clone());
            shuriken.setVelocity(direction.clone().multiply(2.8));
            shuriken.getPersistentDataContainer().set(
                    riftbornProjectileKey, PersistentDataType.BYTE, (byte) 1);
            volley.add(shuriken);
        }

        // One task draws a purple trail behind every shuriken still in flight.
        new BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                boolean anyInFlight = false;
                for (Snowball flying : volley) {
                    if (!flying.isValid()) continue;
                    anyInFlight = true;
                    Location at = flying.getLocation();
                    at.getWorld().spawnParticle(Particle.DUST, at, 1, .02, .02, .02, 0, RIFT_PURPLE);
                    if (ticks % 2 == 0) at.getWorld().spawnParticle(Particle.PORTAL, at, 1, .05, .05, .05, .05);
                }
                if (!anyInFlight || ++ticks > 80) cancel();
            }
        }.runTaskTimer(this, 1L, 1L);

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0f, 1.55f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_PEARL_THROW, .65f, 1.8f);
        ringFacing(player.getWorld(), eye.clone().add(direction.clone().multiply(0.9)), direction,
                0.6, 14, Particle.DUST, RIFT_PURPLE);
        player.getWorld().spawnParticle(Particle.PORTAL, eye, 10, .3, .25, .3, .25);
        player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, eye, 8, .3, .25, .3, .08);
        player.sendActionBar(Component.text(ChatColor.LIGHT_PURPLE + "✦ RIFTBORN VOLLEY ✦"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onRiftbornShurikenHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball shuriken)
                || !shuriken.getPersistentDataContainer().has(
                        riftbornProjectileKey, PersistentDataType.BYTE)) return;

        shuriken.getPersistentDataContainer().remove(riftbornProjectileKey);
        Player shooter = shuriken.getShooter() instanceof Player p ? p : null;
        Location impact = shuriken.getLocation().clone();
        impact.getWorld().spawnParticle(Particle.DUST, impact, 6, .15, .15, .15, 0, RIFT_PURPLE);
        impact.getWorld().spawnParticle(Particle.PORTAL, impact, 4, .1, .1, .1, .1);

        if (event.getHitEntity() instanceof Player target
                && shooter != null && target != shooter && !target.isDead()) {
            target.damage(8.0, shooter); // 4 hearts; normal damage pipeline preserves Totem use.
            Vector push = target.getLocation().toVector().subtract(impact.toVector());
            if (push.lengthSquared() > 0.001) {
                target.setVelocity(target.getVelocity().add(push.normalize().multiply(.22).setY(.12)));
            }
            target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0),
                    7, .2, .3, .2, .04);
            target.getWorld().playSound(target.getLocation(), Sound.ITEM_TRIDENT_HIT, .7f, 1.65f);
        }

        if (shooter != null && shooter.isOnline()) animateRiftbornReturn(shooter, impact);
        shuriken.remove();
    }

    private void animateRiftbornReturn(Player shooter, Location from) {
        final Location start = from.clone();
        final UUID shooterId = shooter.getUniqueId();
        new BukkitRunnable() {
            private int step = 0;

            @Override public void run() {
                Player owner = Bukkit.getPlayer(shooterId);
                if (owner == null || !owner.isOnline() || !owner.getWorld().equals(start.getWorld())
                        || step >= 12) {
                    if (owner != null && owner.isOnline() && owner.getWorld().equals(start.getWorld())) {
                        owner.getWorld().playSound(owner.getLocation(), Sound.BLOCK_PORTAL_TRAVEL,
                                .35f, 1.8f);
                    }
                    cancel();
                    return;
                }
                Location destination = owner.getEyeLocation();
                double progress = (step + 1) / 12.0;
                Location point = start.clone().add(destination.toVector()
                        .subtract(start.toVector()).multiply(progress));
                World world = point.getWorld();
                world.spawnParticle(Particle.DUST, point, 3, .07, .07, .07, 0, RIFT_PURPLE);
                world.spawnParticle(Particle.PORTAL, point, 1, .05, .05, .05, .1);
                if (step == 0) world.playSound(start, Sound.BLOCK_PORTAL_AMBIENT, .3f, 1.7f);
                step++;
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void throwHarpoon(Player p) {
        if (!ready(p, "skypiercer-harpoon", 20)) return;

        // Launch a real trident projectile carrying the custom spear item.
        // The held Netherite Spear remains a normal spear for melee combat.
        Trident projectile = p.launchProjectile(Trident.class);
        ItemStack spearItem = p.getInventory().getItemInMainHand().clone();
        spearItem.setAmount(1);
        projectile.setItem(spearItem);
        projectile.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        projectile.setDamage(0.0);
        projectile.getPersistentDataContainer().set(
                harpoonProjectileKey, PersistentDataType.BYTE, (byte) 1);
        projectile.setVelocity(p.getEyeLocation().getDirection().normalize().multiply(2.7));
        projectile.setShooter(p);

        Location launch = p.getEyeLocation();
        Vector throwDirection = launch.getDirection().normalize();
        p.getWorld().playSound(launch, Sound.ITEM_TRIDENT_THROW, 1.0f, 0.8f);
        ringFacing(p.getWorld(), launch.clone().add(throwDirection.clone().multiply(1.0)), throwDirection,
                0.45, 10, Particle.DUST, SKY_WHITE);
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, launch, 5, .08, .08, .08, .025);

        // Bright trail behind the harpoon while it flies.
        new BukkitRunnable() {
            int ticks = 0;
            @Override public void run() {
                if (!projectile.isValid() || ++ticks > 60) {
                    cancel();
                    return;
                }
                Location at = projectile.getLocation();
                at.getWorld().spawnParticle(Particle.DUST, at, 2, .04, .04, .04, 0, SKY_WHITE);
                at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 1, .03, .03, .03, .01);
            }
        }.runTaskTimer(this, 1L, 1L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHarpoonProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Trident projectile)
                || !projectile.getPersistentDataContainer().has(
                        harpoonProjectileKey, PersistentDataType.BYTE)
                || !(projectile.getShooter() instanceof Player shooter)) return;

        projectile.getPersistentDataContainer().remove(harpoonProjectileKey);
        if (e.getHitEntity() instanceof Player target && target != shooter && !target.isDead()) {
            target.damage(34.82, shooter);
            target.getWorld().spawnParticle(Particle.CRIT,
                    target.getLocation().add(0, 1, 0), 8, .2, .3, .2, .04);
            particleRing(target.getWorld(), target.getLocation().add(0, 1, 0), 0.8, 12,
                    Particle.DUST, SKY_WHITE, 0.0);
            target.getWorld().playSound(target.getLocation(), Sound.ITEM_TRIDENT_HIT, 1.0f, .75f);

            new BukkitRunnable() {
                int reelTicks = 0;

                @Override public void run() {
                    if (!shooter.isOnline() || !target.isOnline()
                            || !shooter.getWorld().equals(target.getWorld()) || target.isDead()
                            || reelTicks++ >= 12) {
                        cancel();
                        return;
                    }
                    Vector pull = shooter.getLocation().add(0, 1, 0).toVector()
                            .subtract(target.getLocation().toVector());
                    if (pull.lengthSquared() < 2.25) {
                        target.setVelocity(new Vector(0, .12, 0));
                        cancel();
                        return;
                    }
                    target.setVelocity(pull.normalize().multiply(1.05).setY(.28));
                    // Rope between the wielder and the reeled-in target.
                    particleLine(target.getWorld(), shooter.getLocation().add(0, 1.2, 0),
                            target.getLocation().add(0, 1, 0), 12, Particle.DUST, CHAIN_GRAY);
                    target.getWorld().spawnParticle(Particle.CRIT,
                            target.getLocation().add(0, 1, 0), 1, .05, .08, .05, .003);
                }
            }.runTaskTimer(PvpLivesPlugin.this, 0L, 2L);
        } else if (e.getHitBlock() != null) {
            projectile.getWorld().playSound(projectile.getLocation(),
                    Sound.BLOCK_CHAIN_HIT, .8f, 1.2f);
            projectile.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, projectile.getLocation(),
                    8, .15, .15, .15, .08);
        }
        // Remove it after impact; this custom harpoon is not a pickup item.
        Bukkit.getScheduler().runTask(this, projectile::remove);
    }

    private void tidalCrash(Player p) {
        if (!ready(p, "tidal-crash", 18)) return;

        // Chain Lightning: strike the first player in the direction the trident user
        // is aiming, then jump to up to two nearby players. Lightning is visual-only;
        // damage uses Bukkit's normal damage pipeline so Totems still work.
        World world = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        Player first = null;
        double bestDistance = 25.0;

        for (Entity entity : p.getNearbyEntities(25, 25, 25)) {
            if (!(entity instanceof Player target) || target == p || target.isDead()
                    || !target.getWorld().equals(world)) continue;
            Vector toward = target.getEyeLocation().toVector().subtract(eye.toVector());
            double distance = toward.length();
            if (distance > 25.0 || distance < 0.1) continue;
            if (direction.dot(toward.normalize()) < 0.88) continue;
            if (distance < bestDistance && p.hasLineOfSight(target)) {
                first = target;
                bestDistance = distance;
            }
        }

        world.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1.0f, 1.0f);
        Location muzzle = eye.clone().add(direction.clone().multiply(1.2));
        world.spawnParticle(Particle.ELECTRIC_SPARK, muzzle, 10, .15, .15, .15, .1);
        ringFacing(world, muzzle, direction, 0.45, 10, Particle.DUST, STORM_BLUE);
        if (first == null) {
            // Nothing in the line of fire: a short fizzling arc so the cast still reads clearly.
            lightningArc(world, muzzle, eye.clone().add(direction.clone().multiply(5.0)));
            return;
        }

        List<Player> chain = new ArrayList<>();
        chain.add(first);
        Player previous = first;
        while (chain.size() < 3) {
            Player next = null;
            double nearest = 7.0;
            for (Entity entity : previous.getNearbyEntities(7, 7, 7)) {
                if (!(entity instanceof Player candidate) || candidate == p
                        || candidate.isDead() || chain.contains(candidate)) continue;
                double distance = candidate.getLocation().distance(previous.getLocation());
                if (distance < nearest) {
                    nearest = distance;
                    next = candidate;
                }
            }
            if (next == null) break;
            chain.add(next);
            previous = next;
        }

        Location arcStart = eye.clone().add(0, -0.3, 0).add(direction.clone().multiply(0.8));
        for (int i = 0; i < chain.size(); i++) {
            Player target = chain.get(i);
            // Damage first, visuals second: a visual problem must never be able to skip the hit.
            target.damage(8.0, p);

            Location strikeAt = target.getLocation().add(0, .2, 0);
            Location chest = target.getLocation().add(0, 1, 0);
            world.strikeLightningEffect(strikeAt);
            lightningArc(world, arcStart, chest);
            particleRing(world, target.getLocation(), 0.8, 10, Particle.DUST, STORM_BLUE, 0.2);
            world.spawnParticle(Particle.ELECTRIC_SPARK, chest, 12, .35, .55, .35, .16);
            // FLASH takes a color on 1.21.11; calling it without one throws.
            world.spawnParticle(Particle.FLASH, chest, 1, 0, 0, 0, 0, Color.fromRGB(190, 220, 255));
            world.playSound(target.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER,
                    .8f, 1.25f - (i * .12f));
            arcStart = chest;
        }
    }

    private void beginStormloaderCharge(Player player) {
        UUID id = player.getUniqueId();
        if (!ready(player, "stormloader-rapid-fire", 60)) return;
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, .9f, .8f);

        // Charge-up: sparks gather at the crossbow and build in intensity until it fires.
        new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                if (!player.isOnline() || elapsed >= 200) {
                    cancel();
                    return;
                }
                ItemStack holding = player.getInventory().getItemInMainHand();
                if (holding.getType() != Material.CROSSBOW || !isCustomWeapon(holding)
                        || !hasWeaponName(holding, "STORMLOADER")) {
                    cancel();
                    return;
                }
                Location eyeLoc = player.getEyeLocation();
                Location hand = eyeLoc.clone().add(eyeLoc.getDirection().multiply(0.8)).add(0, -0.35, 0);
                player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, hand, 1 + elapsed / 60, .15, .15, .15, .04);
                if (elapsed % 40 == 0) {
                    ringFacing(player.getWorld(), hand, eyeLoc.getDirection(), 0.4, 8, Particle.DUST, STORM_BLUE);
                }
                elapsed += 5;
            }
        }.runTaskTimer(this, 5L, 5L);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline()) return;
            ItemStack held = player.getInventory().getItemInMainHand();
            if (held.getType() != Material.CROSSBOW || !isCustomWeapon(held)
                    || !hasWeaponName(held, "STORMLOADER")) {
                return;
            }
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
                        cancel();
                        return;
                    }
                    int arrowSlot = findArrowSlot(player);
                    boolean infiniteAmmo = current.containsEnchantment(Enchantment.INFINITY);
                    if (arrowSlot < 0 && !infiniteAmmo) {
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
                    Location muzzleAt = player.getEyeLocation();
                    muzzleAt.add(muzzleAt.getDirection().multiply(1.1));
                    player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, muzzleAt, 2, .05, .05, .05, .04);
                    player.getWorld().spawnParticle(Particle.END_ROD, muzzleAt, 1, .02, .02, .02, .01);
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
        expandingRing(at.getWorld(), at, 3.0, 3, 16, Particle.FLAME, null);
        at.getWorld().spawnParticle(Particle.CRIT, at, 6, .28, .18, .28, .035);
        at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 8, .25, .18, .25, .05);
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
            if (args.length == 1) return partialMatches(args[0], List.of("mace", "armor", "reset"));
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
            p.sendMessage(ChatColor.GREEN + "SKYREND given.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("armor")) {
            giveSkyfallArmor(p);
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { p.sendMessage(ChatColor.RED + "Player must be online."); return true; }
            setLives(target, 2);
            p.sendMessage(ChatColor.GREEN + "Lives reset for " + target.getName() + ".");
            return true;
        }
        p.sendMessage(ChatColor.YELLOW + "Usage: /pvpitems mace | /pvpitems armor | /pvpitems reset <player>");
        return true;
    }
}