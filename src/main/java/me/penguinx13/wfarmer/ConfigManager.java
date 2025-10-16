package me.penguinx13.wfarmer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

   

public class ConfigManager {
    private final JavaPlugin plugin;
    private FileConfiguration config;

    
    public Map<Material, Integer> corpRewards = new HashMap<>();
    public Map<Block, Material> brokenBlocks = new HashMap<>();
    public Map<UUID, Integer> playerEarnings = new HashMap<>(); // Словник для зберігання сум валюти гравців

    public Map<UUID, Integer> blocksBroken = new HashMap<>();
    public int backpack;
    public double costmultiplier;
    
    public int minX, minY, minZ, maxX, maxY, maxZ;
    public Location minLocation;
    public Location maxLocation;

    public boolean randomPlace;
	
    
    
    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    public void loadConfig() {
    	corpRewards.clear();

        ConfigurationSection corpsSection = config.getConfigurationSection("corps");
        if (corpsSection != null) {
            for (String corpKey : corpsSection.getKeys(false)) {
                ConfigurationSection corpData = corpsSection.getConfigurationSection(corpKey);
                if (corpData != null) {
                    String corpName = corpData.getString("corp");
                    Material corpType = Material.matchMaterial(corpName);
                    if (corpType != null) {
                        int reward = corpData.getInt("cost", 0);
                        corpRewards.put(corpType, reward);
                    } else {
                    	plugin.getLogger().warning("Invalid block in blocks." + corpKey + ".block: " + corpName);
                    }
                }
            }
        }
    	
        String worldName = config.getString("location.world");
        minX = config.getInt("location.minX");
        minY = config.getInt("location.minY");
        minZ = config.getInt("location.minZ");
        maxX = config.getInt("location.maxX");
        maxY = config.getInt("location.maxY");
        maxZ = config.getInt("location.maxZ");

        minLocation = new Location(plugin.getServer().getWorld(worldName), minX, minY, minZ);
        maxLocation = new Location(plugin.getServer().getWorld(worldName), maxX, maxY, maxZ);
        
        randomPlace = config.getBoolean("randomPlace");
        backpack = config.getInt("defaultValues.backpack");
        costmultiplier = config.getDouble("defaultValues.costmultiplier");
    }
    public ConfigurationSection getBlockData(String corpKey) {
        return config.getConfigurationSection("corps." + corpKey);
    }

    public List<String> getBlockKeys() {
        Set<String> keySet = config.getConfigurationSection("corps").getKeys(false);
        return new ArrayList<>(keySet);
    }

}