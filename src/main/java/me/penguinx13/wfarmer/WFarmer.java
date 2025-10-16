package me.penguinx13.wfarmer;

import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import net.milkbowl.vault.economy.Economy;


public class WFarmer extends JavaPlugin implements Listener {
	private ConfigManager config;
	private DataConfigManager data;
	private BlockBreakListener blockBreakListener;
    @SuppressWarnings("unused")
	private Placeholders placeholders;


    @Override
    public void onEnable() {
    	saveDefaultConfig();
    	config = new ConfigManager(this);
    	config.loadConfig();
    	
    	data = new DataConfigManager(this);
    	data.setupDataConfig();
    	
        blockBreakListener = new BlockBreakListener(config, this, data);
        getServer().getPluginManager().registerEvents(blockBreakListener, this);
        getCommand("wfarmer").setExecutor(new CommandsExecutor(this, data));

        placeholders = new Placeholders(this);
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new Placeholders(this).register();
            getLogger().info("Плейсхолдери WFarmer зареестрированы успешно!");
        }
    }
    
    public int getCurrencyCount(Player player) {
        return config.playerEarnings.getOrDefault(player.getUniqueId(), 0);
    }
    
    public double getBlockReward(Player player, Material blockType) {
        if (data != null && config != null) {
            ConfigurationSection playerSection = data.getDataConfig().getConfigurationSection("players." + player.getName());

            if (playerSection != null) {
                double costMultiplier = playerSection.getDouble("costmultiplier", config.costmultiplier);
				Integer reward = config.corpRewards.get(blockType);

                
                if (reward != null) {
                    return reward * costMultiplier;
                }  
            }
        }
        Integer reward = config.corpRewards.get(blockType);
        return reward;
    }

    public double getCostMultiplier(Player player) {
        ConfigurationSection playerSection = data.getDataConfig().getConfigurationSection("players." + player.getName());
        double costMultiplier = playerSection != null ? playerSection.getDouble("costmultiplier") : getConfig().getDouble("defaultValues.costmultiplier");
        return costMultiplier;
    }

    
    public int getBackpackSize(Player player) {
    	ConfigurationSection playerSection = data.getDataConfig().getConfigurationSection("players." + player.getName());
    	int backpackSize = playerSection != null ? playerSection.getInt("backpack") : getConfig().getInt("defaultValues.backpack");
    	return backpackSize;
    }
    
    public int getBlocksBroken(Player player) {
    	UUID playerId = player.getUniqueId();
    	int blocksBrokenByPlayer = config.blocksBroken.getOrDefault(playerId, 0);
    	return blocksBrokenByPlayer;
    }
    
    public void claimCurrencyReward(Player player) {
        UUID playerId = player.getUniqueId();
        
        // Перевірка, чи об'єкт config не є нульовим
        if (config != null) {
            int currencyEarned = config.playerEarnings.getOrDefault(playerId, 0);
            
            // Додаємо гравцю зарплату
            Economy economy = getServer().getServicesManager().getRegistration(Economy.class).getProvider();
            economy.depositPlayer(player, currencyEarned);

            player.sendMessage("§fВы получили зарплату §6" + currencyEarned + "$");
            config.playerEarnings.remove(playerId);
            
            // Видаляємо кількість зламаних блоків гравця
            config.blocksBroken.remove(playerId);
        } else {
            // Обробка випадку, коли config є нульовим
        	getLogger().info("config = null");
        }
    }
    
    public void showPlayerInfo(Player player) {
        UUID playerId = player.getUniqueId();
        int currencyEarned = config.playerEarnings.getOrDefault(playerId, 0);
        int blocksBrokenByPlayer = config.blocksBroken.getOrDefault(playerId, 0);
        
        if (config != null) {
            ConfigurationSection playerSection = data.getDataConfig().getConfigurationSection("players." + player.getName());
            
            if (playerSection != null) {
                int backpackSize = playerSection.getInt("backpack", config.backpack);
                player.sendMessage("§f---------------------[§6Ферма§f]---------------------");
                player.sendMessage("§fОжидаемая зарплата: §6" + currencyEarned + "$");
                player.sendMessage("§fРюкзак: §e" + blocksBrokenByPlayer + "§f/§6" + backpackSize);
                player.sendMessage("§f§n-------------------------------------------------");
            } else {
                // Обробка випадку, коли не вдалося отримати playerSection
            }
        } else {
            getLogger().info("config = null"); // Обробка випадку, коли config нульовий
        }
    }
}