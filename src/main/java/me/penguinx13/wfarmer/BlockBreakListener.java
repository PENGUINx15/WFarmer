package me.penguinx13.wfarmer;

import java.util.*;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.scheduler.BukkitRunnable;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BlockBreakListener implements Listener {
	private static final Logger log = LoggerFactory.getLogger(BlockBreakListener.class);
	private final ConfigManager config;
	private final WFarmer plugin;
	private final DataConfigManager data;
	private final Random random = new Random();

	// Интервалы
	private static final long PLANT_DELAY_TICKS = 200L;
	private static final long GROWTH_TICK_INTERVAL = 60L;

	public BlockBreakListener(ConfigManager config, WFarmer plugin, DataConfigManager data) {
		this.config = config;
		this.plugin = plugin;
		this.data = data;
	}

	@EventHandler
	public void onBlockBreak(BlockBreakEvent event) {
		Player player = event.getPlayer();
		Block brokenBlock = event.getBlock();
		Location blockLocation = brokenBlock.getLocation();

		UUID playerId = player.getUniqueId();
		int blocksBrokenByPlayer = config.blocksBroken.getOrDefault(playerId, 0);

		if (!isLocationInRange(blockLocation, config.minLocation, config.maxLocation)) {
			return;
		}
		if (data == null) {
			plugin.getLogger().warning("data = null in BlockBreakListener");
			return;
		}

		Material type = brokenBlock.getType();
		if (isSupportedCrop(type)) {
			player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
					new TextComponent("§6" + type.name() + "§f not supported"));
			event.setCancelled(true);
			return;
		}

		BlockData bd = brokenBlock.getBlockData();
		if (!(bd instanceof Ageable ageable)) {
			event.setCancelled(true);
			return;
		}
        int age = ageable.getAge();
		int maxAge = ageable.getMaximumAge();
		if (age < maxAge) {
			event.setCancelled(true);
			player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
					new TextComponent("§6" + type.name() + "§f еще не выросла."));
			return;
		}

		ConfigurationSection playerSection = data.getDataConfig().getConfigurationSection("players." + player.getName());
		double costMultiplier = playerSection != null
				? playerSection.getDouble("costmultiplier", plugin.getConfig().getDouble("defaultValues.costmultiplier"))
				: plugin.getConfig().getDouble("defaultValues.costmultiplier");
		int backpackSize = playerSection != null
				? playerSection.getInt("backpack", plugin.getConfig().getInt("defaultValues.backpack"))
				: plugin.getConfig().getInt("defaultValues.backpack");
		if (blocksBrokenByPlayer >= backpackSize) {
			event.setCancelled(true);
			player.sendMessage("§cВы переполнены, сдайте ресурсы!");
			return;
		}
		if (!config.corpRewards.containsKey(type)) {
			event.setCancelled(true);
			return;
		}
		double reward = config.corpRewards.get(type);
		if (reward <= 0) {
			player.sendMessage("Ошибка при получении валюты");
			return;
		}
		reward *= costMultiplier;
		int newBlocksBroken = blocksBrokenByPlayer + 1;
		config.blocksBroken.put(playerId, newBlocksBroken);

		double currentEarningsDouble = config.playerEarnings.getOrDefault(playerId, 0);
		currentEarningsDouble += reward;
		int newEarnings = (int) currentEarningsDouble;
		config.playerEarnings.put(playerId, newEarnings);
		brokenBlock.setType(Material.AIR);
		player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
				new TextComponent("§fВы сломали §6" + prettifyMaterialName(type) + "§f и получили §6" + reward + "$"));
		if (config.randomPlace) {
			List<Material> rewardMaterials = new ArrayList<>();
			for (String blockKey : config.getBlockKeys()) {
				ConfigurationSection blockData = config.getBlockData(blockKey);
				int chance = blockData.getInt("chance");
				Material m = Material.matchMaterial(Objects.requireNonNull(blockData.getString("block")));
				if (m == null) continue;
				for (int i = 0; i < Math.max(0, chance); i++) {
					rewardMaterials.add(m);
				}
			}
			if (!rewardMaterials.isEmpty()) {
				Material randomMaterial = rewardMaterials.get(random.nextInt(rewardMaterials.size()));
				config.brokenBlocks.put(brokenBlock, randomMaterial);
			} else {

				config.brokenBlocks.put(brokenBlock, type);
			}
		} else {
			config.brokenBlocks.put(brokenBlock, type);
		}

		startPlantingTimer(brokenBlock, type);
	}

	private boolean isSupportedCrop(Material m) {
		return m != Material.WHEAT && m != Material.CARROTS && m != Material.POTATOES && m != Material.BEETROOTS;
	}

	private String prettifyMaterialName(Material m) {
		return m.name().toLowerCase().replace('_', ' ');
	}

	public boolean isLocationInRange(Location location, Location minLocation, Location maxLocation) {
		double x = location.getX();
		double y = location.getY();
		double z = location.getZ();

		return x >= Math.min(minLocation.getX(), maxLocation.getX())
				&& x <= Math.max(minLocation.getX(), maxLocation.getX())
				&& y >= Math.min(minLocation.getY(), maxLocation.getY())
				&& y <= Math.max(minLocation.getY(), maxLocation.getY())
				&& z >= Math.min(minLocation.getZ(), maxLocation.getZ())
				&& z <= Math.max(minLocation.getZ(), maxLocation.getZ());
	}

	private void startPlantingTimer(Block block, Material originalCrop) {
		new BukkitRunnable() {
			@Override
			public void run() {
				if (!block.getChunk().isLoaded()) {
					return;
				}
				if (!block.getType().isAir()) {
					config.brokenBlocks.remove(block);
					return;
				}

				Material toPlant = config.brokenBlocks.getOrDefault(block, originalCrop);
				if (isSupportedCrop(toPlant)) {
					config.brokenBlocks.remove(block);
					return;
				}
				try {
					block.setType(toPlant, false);
					BlockData bd = block.getBlockData();
					if (bd instanceof Ageable ageable) {
						ageable.setAge(0);
						block.setBlockData(ageable, false);
					}
				} catch (Exception ex) {
					plugin.getLogger().warning("Failed to plant at " + block.getLocation() + ": " + ex.getMessage());
					config.brokenBlocks.remove(block);
					return;
				}
				config.brokenBlocks.remove(block);
				startGrowthTimer(block);
			}
		}.runTaskLater(plugin, PLANT_DELAY_TICKS);
	}

	private void startGrowthTimer(Block block) {
		new BukkitRunnable() {
			@Override
			public void run() {
				if (!block.getChunk().isLoaded()) {
					this.cancel();
					return;
				}

				BlockData bd = block.getBlockData();
				if (!(bd instanceof Ageable ageable)) {
					this.cancel();
					return;
				}

                int age = ageable.getAge();
				int maxAge = ageable.getMaximumAge();

				if (age >= maxAge) {
					this.cancel();
					return;
				}
				ageable.setAge(age + 1);
				block.setBlockData(ageable, false);
            }
		}.runTaskTimer(plugin, GROWTH_TICK_INTERVAL, GROWTH_TICK_INTERVAL);
	}
}