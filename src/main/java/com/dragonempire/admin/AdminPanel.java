package com.dragonempire.admin;

import org.bukkit.*;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.BanList;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class AdminPanel extends JavaPlugin implements Listener, TabExecutor {
    private AdminPanelBridge bridge;
    private final Map<UUID, Profile> profiles = new HashMap<>();
    private final Map<UUID, String> chatActions = new HashMap<>();
    private final Map<UUID, String> editingChain = new HashMap<>();
    private final Map<UUID, Integer> listPages = new HashMap<>();
    private final Map<String, AbuseCommand> abuseCommands = new LinkedHashMap<>();
    private final Map<UUID, String> pendingAbuseNames = new HashMap<>();
    private final Map<UUID, String> selectedAbuseCommands = new HashMap<>();
    private final Map<UUID, LinkedHashSet<UUID>> tpFrom = new HashMap<>();
    private final Map<UUID, UUID> tpTo = new HashMap<>();
    private final Map<UUID, Location> tpCoords = new HashMap<>();
    private final Map<UUID, String> tpWaypoint = new HashMap<>();
    private final Map<UUID, Map<Integer, UUID>> fromSlots = new HashMap<>(), toSlots = new HashMap<>();
    private final Map<UUID, Map<Integer, String>> waypointSlots = new HashMap<>();
    private final Map<UUID, Integer> waypointPages = new HashMap<>();
    private final Map<UUID, Integer> activityLogPages = new HashMap<>();
    private final Map<UUID, Integer> accountPages = new HashMap<>();
    private final Map<UUID, Map<Integer, UUID>> accountSlots = new HashMap<>();
    private final Map<UUID, UUID> selectedAccounts = new HashMap<>();
    private final Set<UUID> mutedPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, PlayerRecord> playerRecords = new HashMap<>();
    private final Map<UUID, Integer> fromPlayerPages = new HashMap<>(), toPlayerPages = new HashMap<>();
    private final Map<String, Waypoint> waypoints = new LinkedHashMap<>();
    private static final String PREFIX = ChatColor.DARK_PURPLE + "DES " + ChatColor.GRAY + "» ";
    private static final String MAIN = ChatColor.DARK_GRAY + "✦ DRAGON EMPIRE | CONTROL";
    private static final String CHAINS = ChatColor.DARK_GRAY + "✦ PERSONAL CHAINS";
    private static final String EDITOR = ChatColor.DARK_GRAY + "✦ CHAIN BUILDER";
    private static final String ABUSE_YOURS = ChatColor.DARK_PURPLE + "✦ YOUR ABUSE COMMANDS";
    private static final String ABUSE_SHARED = ChatColor.DARK_PURPLE + "✦ SHARED COMMANDS";
    private static final String ABUSE_DETAIL = ChatColor.DARK_PURPLE + "✦ COMMAND SETTINGS";
    private static final String DAILY_USE = ChatColor.DARK_GREEN + "✦ DAILY USE";
    private static final String DAILY_TP = ChatColor.DARK_GREEN + "✦ DAILY USE | TP";
    private static final String DAILY_WEATHER = ChatColor.DARK_GREEN + "✦ DAILY USE | WEATHER";
    private static final String DAILY_TIME = ChatColor.DARK_GREEN + "✦ DAILY USE | TIME";
    private static final String DAILY_RULES = ChatColor.DARK_GREEN + "✦ IMPORTANT GAMERULES";
    private static final String WAYPOINTS = ChatColor.DARK_GREEN + "✦ SHARED WAYPOINTS";
    private static final String ACTIVITY_LOG = ChatColor.DARK_AQUA + "✦ ADMIN ACTIVITY LOG";
    private static final String ACCOUNT_LIST = ChatColor.DARK_GREEN + "✦ ACCOUNT MANAGEMENT";
    private static final String ACCOUNT_DETAIL = ChatColor.DARK_GREEN + "✦ PLAYER MANAGEMENT";
    private static final String ACCOUNT_INFO = ChatColor.DARK_AQUA + "✦ ACCOUNT INFORMATION";

    private static final class Step {
        String command; long delay;
        Step(String command, long delay) { this.command = command; this.delay = delay; }
    }
    private static final class Chain {
        String name; List<Step> steps = new ArrayList<>();
        Chain(String name) { this.name = name; }
    }
    private static final class PlayerRecord { String name; long firstJoin, lastJoin, totalPlayMillis, sessionStart; int deaths, kills; }
    private static final class Profile {
        LinkedHashMap<String, Chain> chains = new LinkedHashMap<>();
        Set<String> favourites = new HashSet<>();
    }
    private static final class AbuseCommand {
        String id, name, command; UUID owner; boolean shared;
        AbuseCommand(String id,String name,String command,UUID owner,boolean shared){this.id=id;this.name=name;this.command=command;this.owner=owner;this.shared=shared;}
    }
    private static final class RuleEntry {
        final String name, description; final GameRule<Boolean> rule;
        RuleEntry(String name, String description, GameRule<Boolean> rule) { this.name=name; this.description=description; this.rule=rule; }
    }
    private static final RuleEntry[] IMPORTANT_RULES = new RuleEntry[]{
        new RuleEntry("KEEP INVENTORY","Keep items after respawning",GameRule.KEEP_INVENTORY),
        new RuleEntry("ADVANCE TIME","Allow the day/night cycle to progress",GameRule.DO_DAYLIGHT_CYCLE),
        new RuleEntry("ADVANCE WEATHER","Allow weather to change naturally",GameRule.DO_WEATHER_CYCLE),
        new RuleEntry("MOB SPAWNS","Allow natural mob spawning",GameRule.DO_MOB_SPAWNING),
        new RuleEntry("COMMAND BLOCK OUTPUT","Show command block output to command-block users",GameRule.COMMAND_BLOCK_OUTPUT),
        new RuleEntry("COMMAND FEEDBACK","Show command feedback to the command sender",GameRule.SEND_COMMAND_FEEDBACK),
        new RuleEntry("FIRE SPREAD","Allow fire to spread and burn out",GameRule.DO_FIRE_TICK),
        new RuleEntry("MOB GRIEFING","Allow mobs to change blocks and interact with them",GameRule.MOB_GRIEFING),
        new RuleEntry("NATURAL REGENERATION","Allow players to regenerate health naturally",GameRule.NATURAL_REGENERATION),
        new RuleEntry("INSOMNIA","Allow phantom spawning from lack of sleep",GameRule.DO_INSOMNIA),
        new RuleEntry("PATROL SPAWNING","Allow pillager patrols to spawn",GameRule.DO_PATROL_SPAWNING),
        new RuleEntry("TRADER SPAWNING","Allow wandering traders to spawn",GameRule.DO_TRADER_SPAWNING)
    };
    private static final class Waypoint {
        String id,name,world; double x,y,z;
        Waypoint(String id,String name,String world,double x,double y,double z){this.id=id;this.name=name;this.world=world;this.x=x;this.y=y;this.z=z;}
        Location location(){World w=Bukkit.getWorld(world);return w==null?null:new Location(w,x,y,z);}
    }

    @Override public void onEnable() {
        getDataFolder().mkdirs();
        loadAbuseCommands();
        loadWaypoints();
        loadPlayerRecords();
        loadMutedPlayers();
        for (Player online : Bukkit.getOnlinePlayers()) resumeSession(online);
        getServer().getPluginManager().registerEvents(this, this);
        bridge = new AdminPanelBridge(this);
        Objects.requireNonNull(getCommand("adminpanel")).setExecutor(this);
        Objects.requireNonNull(getCommand("adminpanel")).setTabCompleter(this);
        getLogger().info("Dragon Empire Admin Panel enabled.");
    }
    @Override public void onDisable() { if (bridge != null) bridge.shutdown(); for (UUID id : profiles.keySet()) saveProfile(id); long now=System.currentTimeMillis(); for(Player online:Bukkit.getOnlinePlayers()){PlayerRecord r=record(online.getUniqueId());if(r.sessionStart>0){r.totalPlayMillis+=Math.max(0,now-r.sessionStart);r.sessionStart=0;}} savePlayerRecords();saveMutedPlayers(); }

    private boolean allowed(CommandSender sender) {
        if (sender.hasPermission("dragonempire.admin")) return true;
        sender.sendMessage(PREFIX + ChatColor.RED + "Admin access required.");
        return false;
    }
    private Profile profile(UUID id) { return profiles.computeIfAbsent(id, this::loadProfile); }
    private File profileFile(UUID id) { return new File(new File(getDataFolder(), "profiles"), id + ".yml"); }
    private Profile loadProfile(UUID id) {
        Profile p = new Profile(); File f = profileFile(id);
        if (!f.exists()) return p;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        for (String key : y.getConfigurationSection("chains") == null ? Collections.<String>emptySet() : y.getConfigurationSection("chains").getKeys(false)) {
            Chain c = new Chain(key);
            for (Map<?, ?> row : y.getMapList("chains." + key + ".steps")) {
                Object cmd = row.get("command"), delay = row.get("delay");
                if (cmd != null) c.steps.add(new Step(String.valueOf(cmd), delay instanceof Number ? ((Number) delay).longValue() : 0));
            }
            p.chains.put(key, c);
        }
        p.favourites.addAll(y.getStringList("favourites"));
        return p;
    }
    private void saveProfile(UUID id) {
        Profile p = profiles.get(id); if (p == null) return;
        YamlConfiguration y = new YamlConfiguration();
        for (Chain c : p.chains.values()) {
            List<Map<String,Object>> rows = new ArrayList<>();
            for (Step s : c.steps) { Map<String,Object> row = new LinkedHashMap<>(); row.put("command", s.command); row.put("delay", s.delay); rows.add(row); }
            y.set("chains." + c.name + ".steps", rows);
        }
        y.set("favourites", new ArrayList<>(p.favourites));
        try { File f = profileFile(id); f.getParentFile().mkdirs(); y.save(f); }
        catch (IOException ex) { getLogger().severe("Could not save profile " + id + ": " + ex.getMessage()); }
    }
    private ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material); ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name); meta.setLore(Arrays.asList(lore)); stack.setItemMeta(meta); return stack;
    }
    private void fill(Inventory inv) {
        ItemStack pane = item(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i=0;i<inv.getSize();i++) if (inv.getItem(i)==null) inv.setItem(i,pane);
    }
    private void openMain(Player p) {
        Inventory inv = Bukkit.createInventory(null,54,MAIN);
        inv.setItem(11,item(Material.NETHER_STAR,ChatColor.LIGHT_PURPLE+"ADMIN ABUSE","",ChatColor.GRAY+"Abilities, chaos and server-wide fun",ChatColor.YELLOW+"Click to open"));
        inv.setItem(13,item(Material.WRITABLE_BOOK,ChatColor.AQUA+"COMMAND CHAINS","",ChatColor.GRAY+"Your personal saved sequences",ChatColor.YELLOW+"Click to open"));
        inv.setItem(15,item(Material.PLAYER_HEAD,ChatColor.GREEN+"DAILY USE","",ChatColor.GRAY+"Teleport, weather, time, gamerules and activity log",ChatColor.YELLOW+"Click to open"));
        inv.setItem(49,item(Material.BARRIER,ChatColor.RED+"CLOSE")); fill(inv); p.openInventory(inv);
    }
    private void openAbuse(Player p) {
        Inventory inv=Bukkit.createInventory(null,54,ChatColor.DARK_PURPLE+"✦ ADMIN ABUSE");
        inv.setItem(10,item(Material.LIGHTNING_ROD,ChatColor.YELLOW+"THUNDER CALL","",ChatColor.GRAY+"Strike your targeted location"));
        inv.setItem(12,item(Material.FIREWORK_ROCKET,ChatColor.LIGHT_PURPLE+"LAUNCH","",ChatColor.GRAY+"Launch yourself upward"));
        inv.setItem(14,item(Material.BLAZE_POWDER,ChatColor.RED+"INFERNO","",ChatColor.GRAY+"Ignite a dramatic particle burst"));
        inv.setItem(16,item(Material.ENDER_PEARL,ChatColor.AQUA+"RANDOM TP","",ChatColor.GRAY+"Teleport to a safe nearby spot"));
        inv.setItem(29,item(Material.WRITABLE_BOOK,ChatColor.GREEN+"YOUR COMMANDS","",ChatColor.GRAY+"Your custom Admin Abuse commands",ChatColor.YELLOW+"Click to open"));
        inv.setItem(33,item(Material.BOOKSHELF,ChatColor.AQUA+"SHARED COMMANDS","",ChatColor.GRAY+"Commands shared by all admins",ChatColor.YELLOW+"Click to open"));
        inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK")); fill(inv); p.openInventory(inv);
    }
    private File abuseCommandsFile(){return new File(getDataFolder(),"admin-abuse-commands.yml");}
    private void loadAbuseCommands(){
        abuseCommands.clear(); File f=abuseCommandsFile(); if(!f.exists())return;
        YamlConfiguration y=YamlConfiguration.loadConfiguration(f); if(y.getConfigurationSection("commands")==null)return;
        for(String id:y.getConfigurationSection("commands").getKeys(false)){
            String n=y.getString("commands."+id+".name"),cmd=y.getString("commands."+id+".command"),owner=y.getString("commands."+id+".owner");
            if(n==null||cmd==null||owner==null)continue;
            try{abuseCommands.put(id,new AbuseCommand(id,n,cmd,UUID.fromString(owner),y.getBoolean("commands."+id+".shared",true)));}
            catch(IllegalArgumentException ex){getLogger().warning("Skipping command with invalid owner UUID: "+id);}
        }
    }
    private void saveAbuseCommands(){
        YamlConfiguration y=new YamlConfiguration();
        for(AbuseCommand c:abuseCommands.values()){String path="commands."+c.id;y.set(path+".name",c.name);y.set(path+".command",c.command);y.set(path+".owner",c.owner.toString());y.set(path+".shared",c.shared);}
        try{y.save(abuseCommandsFile());}catch(IOException ex){getLogger().severe("Could not save Admin Abuse commands: "+ex.getMessage());}
    }
    private boolean canManageAbuse(Player p,AbuseCommand c){return p.getUniqueId().equals(c.owner)||p.hasPermission("dragonempire.admin.owner");}
    private void openAbuseList(Player p,boolean shared){
        String title=shared?ABUSE_SHARED:ABUSE_YOURS;Inventory inv=Bukkit.createInventory(null,54,title);int slot=0;
        for(AbuseCommand c:abuseCommands.values()){
            if(shared?!c.shared:!p.getUniqueId().equals(c.owner))continue;if(slot>=45)break;
            inv.setItem(slot++,item(Material.COMMAND_BLOCK,(shared?ChatColor.AQUA:ChatColor.GREEN)+c.name,"",ChatColor.GRAY+"Command: /"+c.command,ChatColor.GRAY+"Created by: "+Bukkit.getOfflinePlayer(c.owner).getName(),ChatColor.YELLOW+"Click to view / run"));
        }
        if(!shared)inv.setItem(49,item(Material.EMERALD,ChatColor.GREEN+"CREATE COMMAND","",ChatColor.GRAY+"Create a custom Admin Abuse command"));
        inv.setItem(45,item(Material.ARROW,ChatColor.WHITE+"BACK"));
        if(slot==0)inv.setItem(22,item(Material.PAPER,ChatColor.GRAY+"NO COMMANDS YET","",ChatColor.DARK_GRAY+(shared?"Shared commands will appear here.":"Create your first custom command.")));
        fill(inv);p.openInventory(inv);
    }
    private void openAbuseCommand(Player p,String key){
        AbuseCommand c=abuseCommands.get(key);if(c==null){openAbuseList(p,false);return;}selectedAbuseCommands.put(p.getUniqueId(),key);
        Inventory inv=Bukkit.createInventory(null,54,ABUSE_DETAIL);
        inv.setItem(13,item(Material.COMMAND_BLOCK,ChatColor.GOLD+c.name,"",ChatColor.GRAY+"Command: /"+c.command,ChatColor.GRAY+"Visibility: "+(c.shared?ChatColor.GREEN+"SHARED":ChatColor.YELLOW+"PRIVATE"),ChatColor.GRAY+"Owner: "+Bukkit.getOfflinePlayer(c.owner).getName()));
        inv.setItem(29,item(Material.LIME_DYE,ChatColor.GREEN+"RUN COMMAND"));
        if(canManageAbuse(p,c)){inv.setItem(31,item(c.shared?Material.ENDER_EYE:Material.PLAYER_HEAD,ChatColor.YELLOW+(c.shared?"MAKE PRIVATE":"MAKE SHARED"),"",ChatColor.GRAY+"Change who can see this command"));inv.setItem(33,item(Material.NAME_TAG,ChatColor.AQUA+"EDIT COMMAND"));inv.setItem(40,item(Material.BARRIER,ChatColor.RED+"DELETE COMMAND"));}
        inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);
    }

    private File activityLogFile(){return new File(getDataFolder(),"admin-activity-log.yml");}
    private void logActivity(Player admin,String action,String details){
        File file=activityLogFile();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);List<Map<?,?>> old=y.getMapList("entries");List<Map<String,Object>> entries=new ArrayList<>();
        for(Map<?,?> row:old){Map<String,Object> copy=new LinkedHashMap<>();for(Map.Entry<?,?> e:row.entrySet())copy.put(String.valueOf(e.getKey()),e.getValue());entries.add(copy);}
        Map<String,Object> entry=new LinkedHashMap<>();entry.put("time",System.currentTimeMillis());entry.put("admin",admin.getName());entry.put("uuid",admin.getUniqueId().toString());entry.put("action",action);entry.put("details",details);entries.add(entry);
        if(entries.size()>500)entries=new ArrayList<>(entries.subList(entries.size()-500,entries.size()));y.set("entries",entries);
        try{y.save(file);}catch(IOException ex){getLogger().severe("Could not save admin activity log: "+ex.getMessage());}
    }
    private void openActivityLog(Player p,int page){
        List<Map<?,?>> entries=YamlConfiguration.loadConfiguration(activityLogFile()).getMapList("entries");int pages=Math.max(1,(entries.size()+44)/45);page=Math.max(0,Math.min(page,pages-1));activityLogPages.put(p.getUniqueId(),page);
        Inventory inv=Bukkit.createInventory(null,54,ACTIVITY_LOG+" "+(page+1)+"/"+pages);int start=entries.size()-1-page*45,slot=0;
        for(int i=start;i>=0&&slot<45;i--){Map<?,?> row=entries.get(i);long time=row.get("time") instanceof Number n?n.longValue():0L;String admin=String.valueOf(row.containsKey("admin")?row.get("admin"):"Unknown");String action=String.valueOf(row.containsKey("action")?row.get("action"):"Unknown");String details=String.valueOf(row.containsKey("details")?row.get("details"):"");String stamp=new java.text.SimpleDateFormat("dd MMM yyyy HH:mm:ss").format(new java.util.Date(time));inv.setItem(slot++,item(Material.PAPER,ChatColor.AQUA+action,"",ChatColor.GRAY+"Admin: "+ChatColor.WHITE+admin,ChatColor.GRAY+"When: "+ChatColor.WHITE+stamp,ChatColor.GRAY+"Details: "+ChatColor.WHITE+details));}
        if(entries.isEmpty())inv.setItem(22,item(Material.BOOK,ChatColor.GRAY+"NO ACTIVITY YET","","Admin actions will appear here."));inv.setItem(45,item(Material.ARROW,ChatColor.WHITE+"BACK"));inv.setItem(48,item(Material.ARROW,ChatColor.YELLOW+"PREVIOUS"));inv.setItem(53,item(Material.ARROW,ChatColor.YELLOW+"NEXT"));fill(inv);p.openInventory(inv);
    }
    private File waypointsFile(){return new File(getDataFolder(),"shared-waypoints.yml");}
    private void loadWaypoints(){
        waypoints.clear();File f=waypointsFile();if(!f.exists())return;YamlConfiguration y=YamlConfiguration.loadConfiguration(f);
        if(y.getConfigurationSection("waypoints")==null)return;
        for(String id:y.getConfigurationSection("waypoints").getKeys(false)){String n=y.getString("waypoints."+id+".name"),w=y.getString("waypoints."+id+".world");if(n!=null&&w!=null)waypoints.put(id,new Waypoint(id,n,w,y.getDouble("waypoints."+id+".x"),y.getDouble("waypoints."+id+".y"),y.getDouble("waypoints."+id+".z")));}
    }
    private void saveWaypoints(){
        YamlConfiguration y=new YamlConfiguration();for(Waypoint w:waypoints.values()){String q="waypoints."+w.id;y.set(q+".name",w.name);y.set(q+".world",w.world);y.set(q+".x",w.x);y.set(q+".y",w.y);y.set(q+".z",w.z);}
        try{y.save(waypointsFile());}catch(IOException ex){getLogger().severe("Could not save shared waypoints: "+ex.getMessage());}
    }
    private ItemStack playerHead(Player target,boolean selected,String section){
        ItemStack head=new ItemStack(Material.PLAYER_HEAD);SkullMeta m=(SkullMeta)head.getItemMeta();m.setOwningPlayer(target);
        m.setDisplayName((selected?ChatColor.GREEN+"✓ ":"")+ChatColor.YELLOW+target.getName());m.setLore(Arrays.asList(ChatColor.GRAY+section,selected?ChatColor.GREEN+"Selected":ChatColor.DARK_GRAY+"Left-click to select"));head.setItemMeta(m);return head;
    }
    private int[] fromHeadSlots(){return new int[]{0,1,2,3,9,10,11,12,27,28,29,30,36,37,38,39};}
    private int[] toHeadSlots(){return new int[]{5,6,7,8,14,15,16,17,32,33,34,35,41,42,43,44};}
    private void openDailyUse(Player p){Inventory inv=Bukkit.createInventory(null,54,DAILY_USE);inv.setItem(20,item(Material.ENDER_PEARL,ChatColor.GREEN+"TP","","Teleport players to players or coordinates",ChatColor.YELLOW+"Click to open"));inv.setItem(22,item(Material.WEATHERED_COPPER,ChatColor.AQUA+"WEATHER","","Change weather across every server world",ChatColor.YELLOW+"Click to open"));inv.setItem(24,item(Material.CLOCK,ChatColor.GOLD+"TIME","","Change time across every server world",ChatColor.YELLOW+"Click to open"));inv.setItem(29,item(Material.COMMAND_BLOCK,ChatColor.GOLD+"IMPORTANT GAMERULES","","View and toggle important gamerules across every server world",ChatColor.YELLOW+"Click to open"));inv.setItem(31,item(Material.PLAYER_HEAD,ChatColor.GREEN+"ACCOUNT MANAGEMENT","","Manage online and offline player accounts",ChatColor.YELLOW+"Click to open"));inv.setItem(33,item(Material.BOOK,ChatColor.AQUA+"ACTIVITY LOG","","View recent admin actions",ChatColor.YELLOW+"Click to open"));inv.setItem(40,item(Material.SHIELD,ChatColor.RED+"REPAIR GOD MODE","","Clear accidental invulnerability from all online non-OP players",ChatColor.YELLOW+"Click to repair"));inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);}

    private File playerRecordsFile(){return new File(getDataFolder(),"player-records.yml");}
    private File mutedPlayersFile(){return new File(getDataFolder(),"muted-players.yml");}
    private PlayerRecord record(UUID id){return playerRecords.computeIfAbsent(id,k->new PlayerRecord());}
    private void loadPlayerRecords(){playerRecords.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(playerRecordsFile());if(y.getConfigurationSection("players")==null)return;for(String key:y.getConfigurationSection("players").getKeys(false)){try{UUID id=UUID.fromString(key);String q="players."+key;PlayerRecord r=new PlayerRecord();r.name=y.getString(q+".name");r.firstJoin=y.getLong(q+".firstJoin");r.lastJoin=y.getLong(q+".lastJoin");r.totalPlayMillis=y.getLong(q+".totalPlayMillis");r.deaths=y.getInt(q+".deaths");r.kills=y.getInt(q+".kills");playerRecords.put(id,r);}catch(IllegalArgumentException ignored){}}}
    private void savePlayerRecords(){YamlConfiguration y=new YamlConfiguration();for(Map.Entry<UUID,PlayerRecord> e:playerRecords.entrySet()){String q="players."+e.getKey();PlayerRecord r=e.getValue();y.set(q+".name",r.name);y.set(q+".firstJoin",r.firstJoin);y.set(q+".lastJoin",r.lastJoin);y.set(q+".totalPlayMillis",r.totalPlayMillis);y.set(q+".deaths",r.deaths);y.set(q+".kills",r.kills);}try{y.save(playerRecordsFile());}catch(IOException ex){getLogger().severe("Could not save player records: "+ex.getMessage());}}
    private void loadMutedPlayers(){mutedPlayers.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(mutedPlayersFile());for(String raw:y.getStringList("muted"))try{mutedPlayers.add(UUID.fromString(raw));}catch(IllegalArgumentException ignored){}}
    private void saveMutedPlayers(){YamlConfiguration y=new YamlConfiguration();List<String> ids=new ArrayList<>();for(UUID id:mutedPlayers)ids.add(id.toString());y.set("muted",ids);try{y.save(mutedPlayersFile());}catch(IOException ex){getLogger().severe("Could not save muted players: "+ex.getMessage());}}
    private void startSession(Player p){PlayerRecord r=record(p.getUniqueId());long now=System.currentTimeMillis();r.name=p.getName();if(r.firstJoin==0)r.firstJoin=now;r.lastJoin=now;r.sessionStart=now;savePlayerRecords();}
    private void resumeSession(Player p){PlayerRecord r=record(p.getUniqueId());if(r.name==null)r.name=p.getName();if(r.firstJoin==0)r.firstJoin=System.currentTimeMillis();r.sessionStart=System.currentTimeMillis();savePlayerRecords();}
    private String accountName(OfflinePlayer p){PlayerRecord r=playerRecords.get(p.getUniqueId());return p.getName()!=null?p.getName():r!=null&&r.name!=null?r.name:p.getUniqueId().toString();}
    @EventHandler public void onPlayerJoin(PlayerJoinEvent e){startSession(e.getPlayer());}
    @EventHandler public void onPlayerQuit(PlayerQuitEvent e){PlayerRecord r=record(e.getPlayer().getUniqueId());if(r.sessionStart>0){r.totalPlayMillis+=Math.max(0,System.currentTimeMillis()-r.sessionStart);r.sessionStart=0;}savePlayerRecords();}
    @EventHandler public void onPlayerDeath(PlayerDeathEvent e){record(e.getEntity().getUniqueId()).deaths++;Player killer=e.getEntity().getKiller();if(killer!=null)record(killer.getUniqueId()).kills++;savePlayerRecords();}
    private String duration(long millis){long sec=Math.max(0,millis/1000),days=sec/86400,hours=(sec%86400)/3600,mins=(sec%3600)/60;return days+"d "+hours+"h "+mins+"m";}
    private String date(long millis){return millis<=0?"Unknown":new java.text.SimpleDateFormat("dd MMM yyyy HH:mm").format(new java.util.Date(millis));}
    private List<OfflinePlayer> knownPlayers(){Map<UUID,OfflinePlayer> unique=new LinkedHashMap<>();for(OfflinePlayer op:Bukkit.getOfflinePlayers())if(op.getName()!=null)unique.put(op.getUniqueId(),op);for(UUID uid:playerRecords.keySet())unique.putIfAbsent(uid,Bukkit.getOfflinePlayer(uid));for(Player online:Bukkit.getOnlinePlayers())unique.put(online.getUniqueId(),online);List<OfflinePlayer> all=new ArrayList<>(unique.values());all.sort((a,b)->{if(a.isOnline()!=b.isOnline())return a.isOnline()?-1:1;return String.CASE_INSENSITIVE_ORDER.compare(accountName(a),accountName(b));});return all;}
    private ItemStack offlinePlayerHead(OfflinePlayer target){ItemStack head=new ItemStack(Material.PLAYER_HEAD);SkullMeta meta=(SkullMeta)head.getItemMeta();meta.setOwningPlayer(target);meta.setDisplayName((target.isOnline()?ChatColor.GREEN:ChatColor.GRAY)+accountName(target));meta.setLore(Arrays.asList(target.isOnline()?ChatColor.GREEN+"ONLINE":ChatColor.RED+"OFFLINE",ChatColor.YELLOW+"Click to manage"));head.setItemMeta(meta);return head;}
    private void openAccountList(Player admin,int page){List<OfflinePlayer> all=knownPlayers();int pages=Math.max(1,(all.size()+44)/45);page=Math.max(0,Math.min(page,pages-1));UUID id=admin.getUniqueId();accountPages.put(id,page);Inventory inv=Bukkit.createInventory(null,54,ACCOUNT_LIST+" "+(page+1)+"/"+pages);Map<Integer,UUID> map=new HashMap<>();int start=page*45;for(int i=start;i<Math.min(start+45,all.size());i++){OfflinePlayer op=all.get(i);int slot=i-start;map.put(slot,op.getUniqueId());inv.setItem(slot,offlinePlayerHead(op));}accountSlots.put(id,map);if(all.isEmpty())inv.setItem(22,item(Material.PAPER,ChatColor.GRAY+"NO PLAYERS FOUND","","Players appear after joining."));inv.setItem(45,item(Material.ARROW,ChatColor.YELLOW+"PREVIOUS"));inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK"));inv.setItem(53,item(Material.ARROW,ChatColor.YELLOW+"NEXT"));fill(inv);admin.openInventory(inv);}
    private OfflinePlayer selectedAccount(Player admin){UUID target=selectedAccounts.get(admin.getUniqueId());return target==null?null:Bukkit.getOfflinePlayer(target);}
    private void openAccountDetail(Player admin){OfflinePlayer target=selectedAccount(admin);if(target==null){openAccountList(admin,0);return;}UUID uid=target.getUniqueId();boolean online=target.isOnline(),muted=mutedPlayers.contains(uid),banned=target.getName()!=null&&Bukkit.getBanList(BanList.Type.NAME).isBanned(target.getName()),whitelisted=target.isWhitelisted();Inventory inv=Bukkit.createInventory(null,54,ACCOUNT_DETAIL);inv.setItem(13,offlinePlayerHead(target));inv.setItem(10,item(Material.IRON_BOOTS,ChatColor.YELLOW+"KICK","","Remove this player from the server",online?ChatColor.GREEN+"Online":ChatColor.GRAY+"Offline"));inv.setItem(12,item(banned?Material.LIME_DYE:Material.BARRIER,ChatColor.RED+(banned?"UNBAN":"BAN"),"",banned?"Remove their server ban":"Ban this player"));inv.setItem(14,item(muted?Material.LIME_DYE:Material.GRAY_DYE,muted?ChatColor.GREEN+"UNMUTE":ChatColor.RED+"MUTE","","Server-wide chat mute",muted?"Currently muted":"Currently not muted"));inv.setItem(16,item(whitelisted?Material.LIME_DYE:Material.GRAY_DYE,whitelisted?ChatColor.GREEN+"REMOVE WHITELIST":ChatColor.AQUA+"WHITELIST","","Toggle server whitelist status"));inv.setItem(31,item(Material.BOOK,ChatColor.AQUA+"ACCOUNT INFO","","Join history, playtime, deaths and kills"));inv.setItem(33,item(Material.ENDER_PEARL,ChatColor.GREEN+"TELEPORT TO PLAYER","",online?"Teleport yourself to this player":"Player is offline"));inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);admin.openInventory(inv);}
    private void openAccountInfo(Player admin){OfflinePlayer target=selectedAccount(admin);if(target==null){openAccountList(admin,0);return;}PlayerRecord r=record(target.getUniqueId());long now=System.currentTimeMillis(),total=r.totalPlayMillis+(r.sessionStart>0?Math.max(0,now-r.sessionStart):0);Inventory inv=Bukkit.createInventory(null,27,ACCOUNT_INFO);inv.setItem(10,item(Material.CLOCK,ChatColor.GOLD+"FIRST JOIN","",date(r.firstJoin)));inv.setItem(11,item(Material.CLOCK,ChatColor.AQUA+"LAST JOIN","",date(r.lastJoin)));inv.setItem(13,item(Material.PLAYER_HEAD,ChatColor.GREEN+"CURRENT SESSION","",target.isOnline()&&r.sessionStart>0?duration(now-r.sessionStart):"Offline"));inv.setItem(14,item(Material.PAPER,ChatColor.YELLOW+"TOTAL PLAYTIME","",duration(total)));inv.setItem(15,item(Material.TOTEM_OF_UNDYING,ChatColor.RED+"DEATHS","",String.valueOf(r.deaths)));inv.setItem(16,item(Material.IRON_SWORD,ChatColor.DARK_RED+"PLAYER KILLS","",String.valueOf(r.kills)));inv.setItem(22,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);admin.openInventory(inv);}
    private void toggleMute(Player admin,OfflinePlayer target){UUID uid=target.getUniqueId();if(mutedPlayers.remove(uid)){admin.sendMessage(PREFIX+ChatColor.GREEN+target.getName()+" can chat again.");logActivity(admin,"UNMUTE",target.getName());}else{mutedPlayers.add(uid);admin.sendMessage(PREFIX+ChatColor.RED+target.getName()+" is now muted server-wide.");logActivity(admin,"MUTE",target.getName());}saveMutedPlayers();openAccountDetail(admin);}
    private void toggleWhitelist(Player admin,OfflinePlayer target){boolean add=!target.isWhitelisted();target.setWhitelisted(add);admin.sendMessage(PREFIX+(add?ChatColor.GREEN+"Added ":"Removed ")+target.getName()+(add?" to":" from")+" the whitelist.");logActivity(admin,"WHITELIST",target.getName()+" "+(add?"added":"removed"));openAccountDetail(admin);}
    private void toggleBan(Player admin,OfflinePlayer target){String name=target.getName();if(name==null){admin.sendMessage(PREFIX+ChatColor.RED+"Unknown player name.");return;}if(Bukkit.getBanList(BanList.Type.NAME).isBanned(name)){Bukkit.getBanList(BanList.Type.NAME).pardon(name);admin.sendMessage(PREFIX+ChatColor.GREEN+"Unbanned "+name+".");logActivity(admin,"UNBAN",name);}else{Bukkit.getBanList(BanList.Type.NAME).addBan(name,"Banned by "+admin.getName(),null,admin.getName());Player online=target.getPlayer();if(online!=null)online.kickPlayer(ChatColor.RED+"You are banned from this server.");admin.sendMessage(PREFIX+ChatColor.RED+"Banned "+name+".");logActivity(admin,"BAN",name);}openAccountDetail(admin);}

    private void openDailyWeather(Player p){Inventory inv=Bukkit.createInventory(null,27,DAILY_WEATHER);inv.setItem(11,item(Material.WATER_BUCKET,ChatColor.AQUA+"RAIN","","Enable rain in every server world"));inv.setItem(13,item(Material.LIGHTNING_ROD,ChatColor.YELLOW+"THUNDER","","Enable thunderstorms in every server world"));inv.setItem(15,item(Material.SUNFLOWER,ChatColor.GOLD+"CLEAR","","Clear rain and thunder in every server world"));inv.setItem(22,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);}
    private void setServerWeather(String weather){for(World world:Bukkit.getWorlds()){if(weather.equals("RAIN")){world.setStorm(true);world.setThundering(false);world.setWeatherDuration(20*60*10);world.setThunderDuration(0);}else if(weather.equals("THUNDER")){world.setStorm(true);world.setThundering(true);world.setWeatherDuration(20*60*10);world.setThunderDuration(20*60*10);}else{world.setStorm(false);world.setThundering(false);world.setWeatherDuration(20*60*10);world.setThunderDuration(20*60*10);}}}
    private void openDailyTime(Player p){Inventory inv=Bukkit.createInventory(null,27,DAILY_TIME);inv.setItem(10,item(Material.YELLOW_DYE,ChatColor.YELLOW+"DAWN","","Set every server world to dawn"));inv.setItem(11,item(Material.SUNFLOWER,ChatColor.GOLD+"DAY","","Set every server world to daytime"));inv.setItem(12,item(Material.CLOCK,ChatColor.YELLOW+"NOON","","Set every server world to noon"));inv.setItem(13,item(Material.COMPASS,ChatColor.GOLD+"AFTERNOON","","Set every server world to afternoon"));inv.setItem(14,item(Material.CLOCK,ChatColor.YELLOW+"EVENING","","Set every server world to evening"));inv.setItem(15,item(Material.REDSTONE_TORCH,ChatColor.BLUE+"NIGHT","","Set every server world to night"));inv.setItem(16,item(Material.BLUE_ICE,ChatColor.DARK_PURPLE+"MIDNIGHT","","Set every server world to midnight"));inv.setItem(22,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);}
    private void setServerTime(long time){for(World world:Bukkit.getWorlds())world.setTime(time);}
    private boolean isRuleEnabledInAllWorlds(GameRule<Boolean> rule){List<World> worlds=Bukkit.getWorlds();if(worlds.isEmpty())return false;for(World world:worlds)if(!Boolean.TRUE.equals(world.getGameRuleValue(rule)))return false;return true;}
    private String ruleStatus(GameRule<Boolean> rule){List<World> worlds=Bukkit.getWorlds();if(worlds.isEmpty())return "UNKNOWN";boolean on=false,off=false;for(World world:worlds){if(Boolean.TRUE.equals(world.getGameRuleValue(rule)))on=true;else off=true;}return on&&off?"MIXED":on?"ON":"OFF";}
    private void openDailyRules(Player p){Inventory inv=Bukkit.createInventory(null,54,DAILY_RULES);for(int i=0;i<IMPORTANT_RULES.length;i++){RuleEntry entry=IMPORTANT_RULES[i];String status=ruleStatus(entry.rule);boolean enabled=status.equals("ON");Material icon=status.equals("MIXED")?Material.YELLOW_DYE:enabled?Material.LIME_DYE:Material.GRAY_DYE;ChatColor color=status.equals("MIXED")?ChatColor.YELLOW:enabled?ChatColor.GREEN:ChatColor.RED;inv.setItem(10+i,item(icon,color+entry.name,"",ChatColor.GRAY+entry.description,ChatColor.GRAY+"All worlds: "+color+status,ChatColor.YELLOW+"Click to toggle in every world"));}inv.setItem(49,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);}
    private void toggleRule(Player p,RuleEntry entry){boolean turnOn=!isRuleEnabledInAllWorlds(entry.rule);for(World world:Bukkit.getWorlds())world.setGameRule(entry.rule,turnOn);logActivity(p,"GAMERULE",entry.name+" set to "+(turnOn?"ON":"OFF")+" in all worlds");p.sendMessage(PREFIX+ChatColor.GREEN+entry.name+" set to "+(turnOn?"ON":"OFF")+" in all server worlds.");openDailyRules(p);}
    private void openDailyTp(Player p){
        UUID id=p.getUniqueId();Inventory inv=Bukkit.createInventory(null,54,DAILY_TP);Set<UUID> selected=tpFrom.computeIfAbsent(id,k->new LinkedHashSet<>());
        List<Player> online=new ArrayList<>(Bukkit.getOnlinePlayers());int fp=Math.max(0,Math.min(fromPlayerPages.getOrDefault(id,0),Math.max(0,(online.size()-1)/fromHeadSlots().length)));int tp=Math.max(0,Math.min(toPlayerPages.getOrDefault(id,0),Math.max(0,(online.size()-1)/toHeadSlots().length)));fromPlayerPages.put(id,fp);toPlayerPages.put(id,tp);
        inv.setItem(20,item(Material.NAME_TAG,ChatColor.GREEN+"FROM ("+(fp+1)+"/"+Math.max(1,(online.size()+fromHeadSlots().length-1)/fromHeadSlots().length)+")","","Players to teleport","Shift + left-click selects multiple","Left-click: next page | Right-click: previous"));
        inv.setItem(24,item(Material.COMPASS,ChatColor.AQUA+"TO ("+(tp+1)+"/"+Math.max(1,(online.size()+toHeadSlots().length-1)/toHeadSlots().length)+")","","Destination player","Left-click: next page | Right-click: previous"));
        Map<Integer,UUID> fm=new HashMap<>(),tm=new HashMap<>();int i=0,start=fp*fromHeadSlots().length;
        for(Player target:online.subList(Math.min(start,online.size()),Math.min(start+fromHeadSlots().length,online.size()))){int slot=fromHeadSlots()[i++];fm.put(slot,target.getUniqueId());inv.setItem(slot,playerHead(target,selected.contains(target.getUniqueId()),"FROM: teleport these players"));}
        i=0;start=tp*toHeadSlots().length;
        for(Player target:online.subList(Math.min(start,online.size()),Math.min(start+toHeadSlots().length,online.size()))){int slot=toHeadSlots()[i++];tm.put(slot,target.getUniqueId());inv.setItem(slot,playerHead(target,target.getUniqueId().equals(tpTo.get(id)),"TO: destination player"));}
        fromSlots.put(id,fm);toSlots.put(id,tm);
        inv.setItem(45,item(Material.LIME_DYE,ChatColor.GREEN+"RUN TP"));
        inv.setItem(47,item(Material.COMPASS,ChatColor.AQUA+"SET COORDINATES","","Enter world x y z in chat"));
        inv.setItem(48,item(Material.WRITABLE_BOOK,ChatColor.GOLD+"SAVE COORDINATES","","Save entered coordinates as a shared waypoint"));
        inv.setItem(49,item(Material.MAP,ChatColor.GOLD+"WAYPOINTS","","Open globally shared coordinates"));
        inv.setItem(51,item(Material.LODESTONE,ChatColor.YELLOW+"SAVE CURRENT LOCATION","","Save your position as a shared waypoint"));
        inv.setItem(53,item(Material.ARROW,ChatColor.WHITE+"BACK"));fill(inv);p.openInventory(inv);
    }
    private void openWaypoints(Player p,int page){
        UUID id=p.getUniqueId();Inventory inv=Bukkit.createInventory(null,54,WAYPOINTS);Set<UUID> selected=tpFrom.computeIfAbsent(id,k->new LinkedHashSet<>());
        List<Player> online=new ArrayList<>(Bukkit.getOnlinePlayers());int fp=Math.max(0,Math.min(fromPlayerPages.getOrDefault(id,0),Math.max(0,(online.size()-1)/fromHeadSlots().length)));fromPlayerPages.put(id,fp);
        List<Waypoint> all=new ArrayList<>(waypoints.values());int pages=Math.max(1,(all.size()+toHeadSlots().length-1)/toHeadSlots().length);page=Math.max(0,Math.min(page,pages-1));waypointPages.put(id,page);
        inv.setItem(20,item(Material.NAME_TAG,ChatColor.GREEN+"FROM ("+(fp+1)+"/"+Math.max(1,(online.size()+fromHeadSlots().length-1)/fromHeadSlots().length)+")","","Players to teleport","Shift + left-click selects multiple","Left-click: next page | Right-click: previous"));
        inv.setItem(24,item(Material.COMPASS,ChatColor.AQUA+"TO ("+(page+1)+"/"+pages+")","","Shared waypoint destination","Left-click: next page | Right-click: previous"));
        Map<Integer,UUID> fm=new HashMap<>();int i=0,startPlayers=fp*fromHeadSlots().length;
        for(Player target:online.subList(Math.min(startPlayers,online.size()),Math.min(startPlayers+fromHeadSlots().length,online.size()))){int slot=fromHeadSlots()[i++];fm.put(slot,target.getUniqueId());inv.setItem(slot,playerHead(target,selected.contains(target.getUniqueId()),"FROM: teleport these players"));}fromSlots.put(id,fm);
        Map<Integer,String> wm=new HashMap<>();int start=page*toHeadSlots().length;
        for(i=start;i<Math.min(start+toHeadSlots().length,all.size());i++){Waypoint w=all.get(i);int slot=toHeadSlots()[i-start];wm.put(slot,w.id);boolean chosen=w.id.equals(tpWaypoint.get(id));inv.setItem(slot,item(Material.LODESTONE,(chosen?ChatColor.GREEN:ChatColor.GOLD)+w.name,"",ChatColor.GRAY+w.world+" "+w.x+" "+w.y+" "+w.z,chosen?ChatColor.GREEN+"Selected":ChatColor.YELLOW+"Click to select"));}
        waypointSlots.put(id,wm);if(all.isEmpty())inv.setItem(33,item(Material.PAPER,ChatColor.GRAY+"NO WAYPOINTS","","Save your current location from the TP menu."));
        inv.setItem(45,item(Material.ARROW,ChatColor.WHITE+"PREVIOUS"));inv.setItem(48,item(Material.ARROW,ChatColor.WHITE+"BACK TO TP"));inv.setItem(50,item(Material.LIME_DYE,ChatColor.GREEN+"RUN TP"));inv.setItem(53,item(Material.ARROW,ChatColor.WHITE+"NEXT"));fill(inv);p.openInventory(inv);
    }
    private void runDailyTp(Player p){
        UUID id=p.getUniqueId();Location dest=null;String wp=tpWaypoint.get(id);UUID to=tpTo.get(id);
        if(wp!=null&&waypoints.containsKey(wp))dest=waypoints.get(wp).location();
        if(dest==null)dest=tpCoords.get(id);
        if(dest==null&&to!=null){Player t=Bukkit.getPlayer(to);if(t!=null)dest=t.getLocation();}
        if(dest==null){p.sendMessage(PREFIX+ChatColor.RED+"Select a TO player, coordinate, or waypoint first.");return;}
        Set<UUID> from=tpFrom.getOrDefault(id,new LinkedHashSet<>());
        String destination=dest.getWorld().getName()+" "+dest.getBlockX()+" "+dest.getBlockY()+" "+dest.getBlockZ();
        if(from.isEmpty()){
            if(wp==null&&!tpCoords.containsKey(id)&&to!=null){Player t=Bukkit.getPlayer(to);if(t!=null){p.teleport(t.getLocation());logActivity(p,"TELEPORT","Teleported self to "+t.getName());p.sendMessage(PREFIX+ChatColor.GREEN+"Teleported you to "+t.getName()+".");return;}}
            p.teleport(dest);logActivity(p,"TELEPORT","Teleported self to "+(wp!=null&&waypoints.containsKey(wp)?"waypoint "+waypoints.get(wp).name:destination));p.sendMessage(PREFIX+ChatColor.GREEN+"Teleported you to the selected destination.");return;
        }
        int count=0;List<String> moved=new ArrayList<>();for(UUID uid:from){Player target=Bukkit.getPlayer(uid);if(target!=null){target.teleport(dest);moved.add(target.getName());count++;}}
        logActivity(p,"TELEPORT","Teleported "+String.join(", ",moved)+" to "+(wp!=null&&waypoints.containsKey(wp)?"waypoint "+waypoints.get(wp).name:destination));
        p.sendMessage(PREFIX+ChatColor.GREEN+"Teleported "+count+" player(s).");
    }
    private void saveWaypoint(Player p,String name,Location loc){
        String n=name.trim().replaceAll("[^A-Za-z0-9 _-]","");if(n.isEmpty()||n.length()>32){p.sendMessage(PREFIX+ChatColor.RED+"Waypoint name must be 1–32 characters.");return;}
        for(Waypoint w:waypoints.values())if(w.name.equalsIgnoreCase(n)){p.sendMessage(PREFIX+ChatColor.RED+"That waypoint name already exists.");return;}
        String id=UUID.randomUUID().toString();waypoints.put(id,new Waypoint(id,n,loc.getWorld().getName(),loc.getX(),loc.getY(),loc.getZ()));saveWaypoints();logActivity(p,"WAYPOINT","Saved shared waypoint "+n+" at "+loc.getWorld().getName()+" "+loc.getBlockX()+" "+loc.getBlockY()+" "+loc.getBlockZ());p.sendMessage(PREFIX+ChatColor.GREEN+"Saved shared waypoint: "+n);refreshClientPageOrInventory(p,"DAILY",()->openWaypoints(p,0));
    }

    private void openChains(Player p,int page) {
        Profile pr=profile(p.getUniqueId()); List<Chain> all=new ArrayList<>(pr.chains.values());
        int pages=Math.max(1,(all.size()+44)/45); page=Math.max(0,Math.min(page,pages-1)); listPages.put(p.getUniqueId(),page);
        Inventory inv=Bukkit.createInventory(null,54,CHAINS+" "+(page+1)+"/"+pages);
        int start=page*45;
        for(int i=start;i<Math.min(start+45,all.size());i++) {
            Chain c=all.get(i); int slot=i-start;
            inv.setItem(slot,item(Material.WRITABLE_BOOK,ChatColor.AQUA+c.name,"",ChatColor.GRAY+"Steps: "+c.steps.size(),ChatColor.GREEN+"Left-click: Run",ChatColor.YELLOW+"Right-click: Edit",ChatColor.RED+"Shift-right: Delete"));
        }
        inv.setItem(45,item(Material.ARROW,ChatColor.WHITE+"PREVIOUS"));
        inv.setItem(48,item(Material.BARRIER,ChatColor.RED+"BACK"));
        inv.setItem(49,item(Material.COMPARATOR,ChatColor.GOLD+"CHAIN BUILDER","",ChatColor.GRAY+"Create a new saved command chain"));
        inv.setItem(53,item(Material.ARROW,ChatColor.WHITE+"NEXT")); fill(inv); p.openInventory(inv);
    }
    private void openEditor(Player p,String name) {
        editingChain.put(p.getUniqueId(), name);
        Chain c=profile(p.getUniqueId()).chains.get(name); if(c==null){openChains(p,0);return;}
        Inventory inv=Bukkit.createInventory(null,54,EDITOR+" | "+name);
        for(int i=0;i<Math.min(45,c.steps.size());i++){
            Step s=c.steps.get(i);
            inv.setItem(i,item(Material.COMMAND_BLOCK,ChatColor.YELLOW+"STEP "+(i+1),"",ChatColor.GRAY+s.command,ChatColor.DARK_GRAY+"Delay after: "+s.delay+" ticks",ChatColor.RED+"Right-click: remove"));
        }
        inv.setItem(45,item(Material.ARROW,ChatColor.WHITE+"BACK"));
        inv.setItem(47,item(Material.ANVIL,ChatColor.GREEN+"ADD COMMAND","",ChatColor.GRAY+"Type a command in chat"));
        inv.setItem(49,item(Material.CLOCK,ChatColor.AQUA+"SET NEXT DELAY","",ChatColor.GRAY+"Set delay for the next added step"));
        inv.setItem(51,item(Material.LIME_DYE,ChatColor.GREEN+"RUN CHAIN"));
        inv.setItem(53,item(Material.NAME_TAG,ChatColor.GOLD+"RENAME CHAIN"));
        fill(inv); p.openInventory(inv);
    }
    private void ask(Player p,String action,String prompt) {
        chatActions.put(p.getUniqueId(),action); p.closeInventory();
        p.sendMessage(PREFIX+ChatColor.YELLOW+prompt);
        p.sendMessage(PREFIX+ChatColor.GRAY+"Type CANCEL to abort.");
    }
    private String clean(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]","");}
    private void execute(Player p,Chain c) {
        if(c.steps.isEmpty()){p.sendMessage(PREFIX+ChatColor.RED+"This chain is empty.");return;}
        p.sendMessage(PREFIX+ChatColor.GREEN+"Executing "+c.name+" ("+c.steps.size()+" steps).");
        long at=0;
        for(Step step:c.steps){ at+=Math.max(0,step.delay); final String cmd=step.command;
            new BukkitRunnable(){public void run(){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),cmd);}}.runTaskLater(this,at);
        }
    }
    @EventHandler public void onChat(AsyncPlayerChatEvent e) {
        UUID id=e.getPlayer().getUniqueId(); if(mutedPlayers.contains(id)){e.setCancelled(true);e.getPlayer().sendMessage(PREFIX+ChatColor.RED+"You are muted and cannot chat.");return;} String action=chatActions.remove(id); if(action==null)return;
        e.setCancelled(true); String message=e.getMessage();
        Bukkit.getScheduler().runTask(this,()->{
            Player p=Bukkit.getPlayer(id); if(p==null)return;
            if(message.equalsIgnoreCase("cancel")){p.sendMessage(PREFIX+ChatColor.RED+"Cancelled.");return;}
            if(action.equals("newabuse-name")){String n=message.trim().replaceAll("[^A-Za-z0-9 _-]","");if(n.isEmpty()||n.length()>32){p.sendMessage(PREFIX+ChatColor.RED+"Use a name between 1 and 32 characters.");refreshClientPageOrInventory(p,"ABUSE",()->openAbuseList(p,false));return;}pendingAbuseNames.put(id,n);ask(p,"newabuse-command","Enter the command to run (without the leading slash):");}
            else if(action.equals("newabuse-command")){String n=pendingAbuseNames.remove(id),command=message.replaceFirst("^/","").trim();if(n==null||command.isEmpty()||command.contains("\n")){p.sendMessage(PREFIX+ChatColor.RED+"Invalid command.");refreshClientPageOrInventory(p,"ABUSE",()->openAbuseList(p,false));return;}String key=UUID.randomUUID().toString();abuseCommands.put(key,new AbuseCommand(key,n,command,id,false));saveAbuseCommands();logActivity(p,"CUSTOM COMMAND","Created private "+n+" (/"+command+")");p.sendMessage(PREFIX+ChatColor.GREEN+"Created private command: "+n);refreshClientPageOrInventory(p,"ABUSE",()->openAbuseList(p,false));}
            else if(action.startsWith("editabuse:")){String key=action.substring(9),command=message.replaceFirst("^/","").trim();AbuseCommand c=abuseCommands.get(key);if(c!=null&&canManageAbuse(p,c)&&!command.isEmpty()&&!command.contains("\n")){c.command=command;saveAbuseCommands();logActivity(p,"CUSTOM COMMAND","Edited "+c.name+" to /"+command);refreshClientPageOrInventory(p,"ABUSE",()->openAbuseCommand(p,key));}else{p.sendMessage(PREFIX+ChatColor.RED+"Could not update that command.");refreshClientPageOrInventory(p,"ABUSE",()->openAbuseList(p,false));}}
            else if(action.equals("tpcoords")){
                String[] a=message.trim().split("\\s+");try{if(a.length!=4)throw new IllegalArgumentException();World w=Bukkit.getWorld(a[0]);if(w==null)throw new IllegalArgumentException();tpCoords.put(id,new Location(w,Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3])));tpWaypoint.remove(id);tpTo.remove(id);p.sendMessage(PREFIX+ChatColor.GREEN+"Coordinate destination selected.");refreshClientPageOrInventory(p,"DAILY",()->openDailyTp(p));}catch(IllegalArgumentException ex){p.sendMessage(PREFIX+ChatColor.RED+"Use: world x y z (with a loaded world name).");refreshClientPageOrInventory(p,"DAILY",()->openDailyTp(p));}
            }
            else if(action.equals("savewaypoint-current-name")){saveWaypoint(p,message,p.getLocation());}
            else if(action.equals("savewaypoint-name")){String n=message.trim();if(n.isEmpty()||n.length()>32){p.sendMessage(PREFIX+ChatColor.RED+"Use a waypoint name between 1 and 32 characters.");openDailyTp(p);return;}pendingAbuseNames.put(id,"WAYPOINT:"+n);ask(p,"savewaypoint-coords","Enter coordinates as: x y z (current world)");}
            else if(action.equals("savewaypoint-coords")){String pending=pendingAbuseNames.remove(id);String[] a=message.trim().split("\\s+");try{if(pending==null||!pending.startsWith("WAYPOINT:")||a.length!=3)throw new IllegalArgumentException();Location loc=new Location(p.getWorld(),Double.parseDouble(a[0]),Double.parseDouble(a[1]),Double.parseDouble(a[2]));saveWaypoint(p,pending.substring(9),loc);}catch(IllegalArgumentException ex){p.sendMessage(PREFIX+ChatColor.RED+"Use coordinates in this format: x y z");openDailyTp(p);}}
            else if(action.equals("newchain")){String n=clean(message);if(n.isEmpty()){p.sendMessage(PREFIX+ChatColor.RED+"Invalid name.");return;}
                Profile pr=profile(id);if(pr.chains.containsKey(n)){p.sendMessage(PREFIX+ChatColor.RED+"That name already exists.");return;}
                pr.chains.put(n,new Chain(n));saveProfile(id);selectedChain.put(id,n);refreshClientPageOrInventory(p,"CHAIN_EDITOR",()->openEditor(p,n));
            } else if(action.startsWith("add:")){String n=action.substring(4);String cmd=message.replaceFirst("^/","").trim();
                if(cmd.isEmpty()||cmd.contains("\n")){p.sendMessage(PREFIX+ChatColor.RED+"Invalid command.");return;}
                Chain c=profile(id).chains.get(n);if(c==null)return;long delay=delayNext.getOrDefault(id,0L);delayNext.remove(id);c.steps.add(new Step(cmd,delay));saveProfile(id);selectedChain.put(id,n);refreshClientPageOrInventory(p,"CHAIN_EDITOR",()->openEditor(p,n));
            } else if(action.startsWith("delay:")){String n=action.substring(6);try{double seconds=Double.parseDouble(message.trim());if(!Double.isFinite(seconds)||seconds<0||seconds>3600)throw new NumberFormatException();long ticks=Math.round(seconds*20.0);delayNext.put(id,ticks);p.sendMessage(PREFIX+ChatColor.GREEN+"Next step delay set to "+seconds+" seconds.");refreshClientPageOrInventory(p,"CHAIN_EDITOR",()->openEditor(p,n));}catch(NumberFormatException ex){p.sendMessage(PREFIX+ChatColor.RED+"Enter seconds only, e.g. 0.5 or 1.5.");}}
            else if(action.startsWith("rename:")){String old=action.substring(7),n=clean(message);Profile pr=profile(id);Chain c=pr.chains.get(old);if(c!=null&&!n.isEmpty()&&!pr.chains.containsKey(n)){pr.chains.remove(old);c.name=n;pr.chains.put(n,c);saveProfile(id);refreshClientPageOrInventory(p,"CHAINS",()->openEditor(p,n));}else{p.sendMessage(PREFIX+ChatColor.RED+"Invalid name or name already exists.");refreshClientPageOrInventory(p,"CHAINS",()->openEditor(p,old));}}
        });
    }
    private final Map<UUID,Long> delayNext=new HashMap<>();
    private final Map<UUID,String> selectedChain=new HashMap<>();

    private void refreshClientPageOrInventory(Player player, String page, Runnable fallback) {
        if (bridge != null && bridge.isConnected(player)) handleClientPacket(player, "PAGE\t" + page);
        else fallback.run();
    }

    private String clientEncode(String value) {
        return java.util.Base64.getEncoder().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void clientPage(Player player, String page, List<String> rows) {
        String payload = String.join("\n", rows);
        bridge.sendTo(player, "DATA\t" + page + "\t" + clientEncode(payload));
    }

    void handleClientPacket(Player player, String packet) {
        if (!player.hasPermission("dragonempire.admin")) {
            bridge.sendTo(player, "ERROR\tACCESS_DENIED");
            return;
        }
        String[] parts = packet.split("\\t", -1);
        if (parts.length < 2) return;
        if (parts[0].equals("PAGE")) {
            String page = parts[1].toUpperCase(Locale.ROOT);
            String pageBase = page.replaceFirst("_\\d+$", "");
            int pageIndex = 0;
            if (!page.equals(pageBase)) try { pageIndex = Math.max(0,Integer.parseInt(page.substring(pageBase.length()+1))); } catch (NumberFormatException ignored) {}
            List<String> rows = new ArrayList<>();
            if (pageBase.startsWith("PLAYER-")) {
                try {
                    OfflinePlayer target = Bukkit.getOfflinePlayer(UUID.fromString(pageBase.substring(7)));
                    UUID uid = target.getUniqueId();
                    boolean online = target.isOnline();
                    boolean muted = mutedPlayers.contains(uid);
                    String name = accountName(target);
                    boolean banned = target.getName()!=null && Bukkit.getBanList(BanList.Type.NAME).isBanned(target.getName());
                    rows.add(name + (online ? "  •  ONLINE" : "  •  OFFLINE") + "|INFO|");
                    if (online) {
                        rows.add("TELEPORT TO PLAYER|ACCOUNT|" + uid + "|TP");
                        rows.add("BRING PLAYER TO ME|ACCOUNT|" + uid + "|BRING");
                        rows.add("KICK PLAYER|ACCOUNT|" + uid + "|KICK");
                    }
                    rows.add((muted ? "UNMUTE PLAYER" : "MUTE PLAYER") + "|ACCOUNT|" + uid + "|MUTE");
                    rows.add((banned ? "UNBAN PLAYER" : "BAN PLAYER") + "|ACCOUNT|" + uid + "|BAN");
                    rows.add((target.isWhitelisted() ? "REMOVE WHITELIST" : "ADD TO WHITELIST") + "|ACCOUNT|" + uid + "|WHITELIST");
                    rows.add("PLAYER INFORMATION|ACCOUNT|" + uid + "|INFO");
                    rows.add("BACK TO PLAYER LIST|PAGE|" + (online ? "PLAYERS_ONLINE" : "PLAYERS_OFFLINE"));
                } catch (IllegalArgumentException ignored) { rows.add("Invalid player profile|INFO|"); }
            } else switch (pageBase) {
                case "OVERVIEW" -> {
                    rows.add("ONLINE PLAYERS|INFO|");
                    rows.add("Connected now: " + Bukkit.getOnlinePlayers().size() + "|INFO|");
                    rows.add("ADMIN ABUSE|PAGE|ABUSE");
                    rows.add("COMMAND CHAINS|PAGE|CHAINS");
                    rows.add("DAILY CONTROLS|PAGE|DAILY");
                    rows.add("PLAYERS|PAGE|PLAYERS");
                    rows.add("ACTIVITY LOG|PAGE|ACTIVITY");
                }
                case "ABUSE" -> {
                    rows.add("Create private custom command|CUSTOM_CREATE_PROMPT|");
                    rows.add("Thunder Call|ABUSE|THUNDER_CALL");
                    rows.add("Launch|ABUSE|LAUNCH");
                    rows.add("Inferno|ABUSE|INFERNO");
                    rows.add("Random Teleport|ABUSE|RANDOM_TP");
                    for (AbuseCommand c : abuseCommands.values()) {
                        if (c.shared || c.owner.equals(player.getUniqueId())) {
                            rows.add((c.shared ? "[SHARED] " : "[PRIVATE] ") + c.name + "|CUSTOM_RUN|" + c.id);
                            if (c.owner.equals(player.getUniqueId()) || player.hasPermission("dragonempire.admin.owner")) {
                                rows.add((c.shared ? "Make private: " : "Make shared: ") + c.name + "|CUSTOM_TOGGLE|" + c.id);
                                rows.add("Edit command: " + c.name + "|CUSTOM_EDIT_PROMPT|" + c.id);
                                rows.add("Delete command: " + c.name + "|CUSTOM_DELETE|" + c.id);
                            }
                        }
                    }
                }
                case "CHAINS" -> {
                    rows.add("CREATE NEW CHAIN|CHAIN_CREATE_PROMPT|");
                    for (Chain chain : profile(player.getUniqueId()).chains.values())
                        rows.add(chain.name + "  •  " + chain.steps.size() + " steps|CHAIN_SELECT|" + chain.name);
                    rows.add("RUN SELECTED CHAIN|CHAIN_RUN_SELECTED|");
                }
                case "CHAIN_EDITOR" -> {
                    String selected = selectedChain.get(player.getUniqueId());
                    Chain chain = selected == null ? null : profile(player.getUniqueId()).chains.get(selected);
                    if (chain == null) { rows.add("No chain selected|INFO|"); break; }
                    rows.add("ADD STEP|CHAIN_ADD_PROMPT|" + selected);
                    rows.add("SET DELAY (SECONDS)|CHAIN_DELAY_PROMPT|" + selected);
                    rows.add("RENAME CHAIN|CHAIN_RENAME_PROMPT|" + selected);
                    rows.add("DELETE CHAIN|CHAIN_DELETE|" + selected);
                    for (int step=0; step<chain.steps.size(); step++) {
                        Step value=chain.steps.get(step);
                        rows.add("STEP "+(step+1)+"  "+value.command+"  ["+(value.delay/20.0)+"s]|CHAIN_STEP_REMOVE|"+selected+"|"+step);
                    }
                }
                case "DAILY" -> {
                    rows.add("TELEPORT & WAYPOINTS|PAGE|DAILY_TP");
                    rows.add("WEATHER CONTROLS|PAGE|DAILY_WEATHER");
                    rows.add("TIME CONTROLS|PAGE|DAILY_TIME");
                    rows.add("GAMERULES|PAGE|DAILY_RULES");
                    rows.add("ACTIVITY LOG|PAGE|ACTIVITY");
                    rows.add("REPAIR INVULNERABILITY|GODFIX|ALL");
                }
                case "DAILY_TP" -> {
                    rows.add("SET COORDINATE DESTINATION|TP_COORDS_PROMPT|");
                    rows.add("RUN SELECTED TELEPORT|RUN_TP|");
                    rows.add("SAVE CURRENT LOCATION|SAVE_WAYPOINT_PROMPT|");
                    rows.add("OPEN SHARED WAYPOINTS|PAGE|DAILY_WAYPOINTS");
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        rows.add("TELEPORT TO " + online.getName() + "|TP_PLAYER|" + online.getUniqueId());
                        rows.add("BRING " + online.getName() + " TO ME|TP_TO_ME|" + online.getUniqueId());
                    }
                }
                case "DAILY_WAYPOINTS" -> {
                    rows.add("SAVE CURRENT LOCATION|SAVE_WAYPOINT_PROMPT|");
                    for (Waypoint w : waypoints.values())
                        rows.add(w.name + " — " + w.world + " " + w.x + " " + w.y + " " + w.z + "|WAYPOINT|" + w.id);
                }
                case "DAILY_WEATHER" -> {
                    rows.add("RAIN|WEATHER|RAIN"); rows.add("THUNDER|WEATHER|THUNDER"); rows.add("CLEAR|WEATHER|CLEAR");
                }
                case "DAILY_TIME" -> {
                    for (String time : new String[]{"DAWN","DAY","NOON","AFTERNOON","EVENING","NIGHT","MIDNIGHT"})
                        rows.add(time + "|TIME|" + time);
                }
                case "DAILY_RULES" -> {
                    for (RuleEntry rule : IMPORTANT_RULES)
                        rows.add(rule.name + " — " + ruleStatus(rule.rule) + "|RULE|" + rule.name);
                }
                case "PLAYERS" -> {
                    rows.add("ONLINE PLAYERS ("+Bukkit.getOnlinePlayers().size()+")|PAGE|PLAYERS_ONLINE");
                    rows.add("OFFLINE PLAYERS|PAGE|PLAYERS_OFFLINE");
                }
                case "PLAYERS_ONLINE", "PLAYERS_OFFLINE" -> {
                    boolean onlineOnly = pageBase.equals("PLAYERS_ONLINE");
                    for (OfflinePlayer target : knownPlayers()) if (target.isOnline() == onlineOnly)
                        rows.add(accountName(target) + (onlineOnly ? "  •  ONLINE" : "  •  OFFLINE") + "|PAGE|PLAYER-" + target.getUniqueId());
                    if (rows.isEmpty()) rows.add(onlineOnly ? "No players online|INFO|" : "No offline players found|INFO|");
                }
                case "ACCOUNTS" -> rows.add("Use PLAYERS for Online and Offline lists|PAGE|PLAYERS");
                case "ACTIVITY" -> {
                    YamlConfiguration y = YamlConfiguration.loadConfiguration(activityLogFile());
                    List<Map<?, ?>> entries = y.getMapList("entries");
                    for (int i = entries.size() - 1; i >= Math.max(0, entries.size() - 40); i--) {
                        Map<?, ?> entry = entries.get(i);
                        rows.add(String.valueOf(entry.get("admin")) + " — " + String.valueOf(entry.get("action")) + ": " + String.valueOf(entry.get("details")) + "|INFO|");
                    }
                    if (rows.isEmpty()) rows.add("No activity recorded yet.|INFO|");
                }
                default -> rows.add("Unknown page|INFO|");
            }
            int pageSize=24;
            if(rows.size()>pageSize){
                int start=Math.min(pageIndex*pageSize,Math.max(0,rows.size()-1));
                List<String> visible=new ArrayList<>(rows.subList(start,Math.min(start+pageSize,rows.size())));
                if(pageIndex>0) visible.add("Previous page|PAGE|"+pageBase+"_"+(pageIndex-1));
                if(start+pageSize<rows.size()) visible.add("Next page|PAGE|"+pageBase+"_"+(pageIndex+1));
                clientPage(player,page,visible);
            } else clientPage(player,page,rows);
            return;
        }
        if (!parts[0].equals("ACTION") || parts.length < 2) return;
        String action = parts[1].toUpperCase(Locale.ROOT);
        try {
            switch (action) {
                case "CHAIN_CREATE_PROMPT" -> ask(player,"newchain","Enter a name for your new personal chain:");
                case "CHAIN_SELECT" -> selectedChain.put(player.getUniqueId(),parts[2]);
                case "CHAIN_EDIT" -> selectedChain.put(player.getUniqueId(),parts[2]);
                case "CHAIN_RUN_SELECTED" -> { String n=selectedChain.get(player.getUniqueId());Chain chain=n==null?null:profile(player.getUniqueId()).chains.get(n);if(chain!=null)execute(player,chain); }
                case "CHAIN_ADD_PROMPT" -> ask(player,"add:"+parts[2],"Enter the command for this step (without the leading slash):");
                case "CHAIN_DELAY_PROMPT" -> ask(player,"delay:"+parts[2],"Enter delay in seconds only (e.g. 0.5 or 1.5):");
                case "CHAIN_RENAME_PROMPT" -> ask(player,"rename:"+parts[2],"Enter the new chain name:");
                case "CUSTOM_CREATE_PROMPT" -> ask(player,"newabuse-name","Enter a name for your private custom command:");
                case "CUSTOM_EDIT_PROMPT" -> ask(player,"editabuse:"+parts[2],"Enter the updated command (without the leading slash):");
                case "CUSTOM_TOGGLE" -> {
                    AbuseCommand command=abuseCommands.get(parts[2]);
                    if(command!=null&&canManageAbuse(player,command)){
                        command.shared=!command.shared;saveAbuseCommands();
                        logActivity(player,"CUSTOM COMMAND",(command.shared?"Shared ":"Made private ")+command.name);
                    }
                }
                case "CUSTOM_DELETE" -> {
                    AbuseCommand command=abuseCommands.get(parts[2]);
                    if(command!=null&&canManageAbuse(player,command)){
                        abuseCommands.remove(parts[2]);saveAbuseCommands();
                        logActivity(player,"CUSTOM COMMAND","Deleted "+command.name);
                    }
                }
                case "TP_COORDS_PROMPT" -> ask(player,"tpcoords","Enter destination as: world x y z");
                case "SAVE_WAYPOINT_PROMPT" -> ask(player,"savewaypoint-current-name","Enter a name for your shared waypoint:");
                case "WEATHER" -> {
                    String weather = parts[2].toUpperCase(Locale.ROOT);
                    if (!Arrays.asList("RAIN","THUNDER","CLEAR").contains(weather)) return;
                    setServerWeather(weather); logActivity(player,"WEATHER",weather+" via client panel");
                    player.sendMessage(PREFIX + ChatColor.GREEN + "Weather updated: " + weather);
                }
                case "TIME" -> {
                    Map<String,Long> times = Map.of("DAWN",0L,"DAY",1000L,"NOON",6000L,"AFTERNOON",9000L,"EVENING",12000L,"NIGHT",13000L,"MIDNIGHT",18000L);
                    Long time = times.get(parts[2].toUpperCase(Locale.ROOT)); if (time == null) return;
                    setServerTime(time); logActivity(player,"TIME",parts[2]+" via client panel");
                }
                case "RULE" -> {
                    for (RuleEntry rule : IMPORTANT_RULES) if (rule.name.equals(parts[2])) {
                        boolean turnOn=!isRuleEnabledInAllWorlds(rule.rule);
                        for(World world:Bukkit.getWorlds()) world.setGameRule(rule.rule,turnOn);
                        logActivity(player,"GAMERULE",rule.name+" set to "+(turnOn?"ON":"OFF")+" via client panel");
                        break;
                    }
                }
                case "GODFIX" -> {
                    int fixed=0;
                    for(Player target:Bukkit.getOnlinePlayers()) if(target.isInvulnerable()){target.setInvulnerable(false);fixed++;}
                    logActivity(player,"GOD MODE REPAIR","Client panel cleared invulnerability from "+fixed+" online player(s), including OPs.");
                    player.sendMessage(PREFIX+ChatColor.GREEN+"God mode repair complete. Fixed "+fixed+" player(s).");
                }
                case "ABUSE" -> {
                    switch(parts[2]) {
                        case "THUNDER_CALL" -> player.getWorld().strikeLightningEffect(player.getTargetBlockExact(64)==null?player.getLocation():player.getTargetBlockExact(64).getLocation());
                        case "LAUNCH" -> player.setVelocity(player.getVelocity().setY(2.2));
                        case "INFERNO" -> { player.getWorld().spawnParticle(org.bukkit.Particle.FLAME,player.getLocation(),100,2,1,2,0.04); player.getWorld().playSound(player.getLocation(),org.bukkit.Sound.ENTITY_BLAZE_SHOOT,1,0.7f); }
                        case "RANDOM_TP" -> { Location loc=player.getLocation(); Location dest=loc.clone().add((Math.random()-.5)*24,0,(Math.random()-.5)*24); dest.setY(player.getWorld().getHighestBlockYAt(dest)+1); if(player.getWorld().getBlockAt(dest).isPassable())player.teleport(dest); }
                        default -> { return; }
                    }
                    logActivity(player,"ADMIN ABUSE",parts[2]+" via client panel");
                }
                case "CUSTOM_RUN" -> {
                    AbuseCommand c=abuseCommands.get(parts[2]);
                    if(c!=null&&(c.shared||c.owner.equals(player.getUniqueId()))){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),c.command);logActivity(player,"CUSTOM COMMAND","Ran "+c.name+" via client panel");}
                }
                case "CHAIN_RUN" -> {
                    Chain c=profile(player.getUniqueId()).chains.get(parts[2]); if(c!=null){logActivity(player,"COMMAND CHAIN","Ran "+c.name+" via client panel");execute(player,c);}
                }
                case "CHAIN_DELETE" -> {
                    Profile pr=profile(player.getUniqueId()); if(pr.chains.remove(parts[2])!=null){saveProfile(player.getUniqueId());logActivity(player,"COMMAND CHAIN","Deleted "+parts[2]+" via client panel");}
                }
                case "CHAIN_STEP_REMOVE" -> {
                    Chain chain=profile(player.getUniqueId()).chains.get(parts[2]);
                    int step=Integer.parseInt(parts[3]);
                    if(chain!=null&&step>=0&&step<chain.steps.size()){chain.steps.remove(step);saveProfile(player.getUniqueId());}
                }
                case "RUN_TP" -> runDailyTp(player);
                case "TP_TO_ME" -> {
                    Player target=Bukkit.getPlayer(UUID.fromString(parts[2]));
                    if(target!=null){target.teleport(player.getLocation());logActivity(player,"TELEPORT","Teleported "+target.getName()+" to admin via client panel");}
                }
                case "TP_PLAYER" -> {
                    Player target=Bukkit.getPlayer(UUID.fromString(parts[2])); if(target!=null){player.teleport(target.getLocation());logActivity(player,"TELEPORT","Teleported to "+target.getName()+" via client panel");}
                }
                case "WAYPOINT" -> {
                    Waypoint waypoint=waypoints.get(parts[2]); if(waypoint!=null&&waypoint.location()!=null){player.teleport(waypoint.location());logActivity(player,"TELEPORT","Teleported to waypoint "+waypoint.name+" via client panel");}
                }
                case "SAVE_WAYPOINT" -> {
                    String name="Waypoint-"+(waypoints.size()+1);
                    String waypointId=UUID.randomUUID().toString();
                    Location loc=player.getLocation();
                    waypoints.put(waypointId,new Waypoint(waypointId,name,loc.getWorld().getName(),loc.getX(),loc.getY(),loc.getZ()));
                    saveWaypoints();
                    logActivity(player,"WAYPOINT","Saved shared waypoint "+name+" from client panel");
                }
                case "ACCOUNT" -> {
                    OfflinePlayer target=Bukkit.getOfflinePlayer(UUID.fromString(parts[2]));
                    switch(parts[3]) {
                        case "KICK" -> {Player online=target.getPlayer();if(online!=null){online.kickPlayer(ChatColor.RED+"Kicked by an administrator.");logActivity(player,"KICK",accountName(target));}}
                        case "MUTE" -> {
                            UUID uid=target.getUniqueId();
                            if(mutedPlayers.remove(uid)){logActivity(player,"UNMUTE",accountName(target));}
                            else {mutedPlayers.add(uid);logActivity(player,"MUTE",accountName(target));}
                            saveMutedPlayers();
                        }
                        case "BAN" -> {
                            String targetName=target.getName();
                            if(targetName!=null&&Bukkit.getBanList(BanList.Type.NAME).isBanned(targetName)){
                                Bukkit.getBanList(BanList.Type.NAME).pardon(targetName);logActivity(player,"UNBAN",targetName);
                            } else if(targetName!=null) {
                                Bukkit.getBanList(BanList.Type.NAME).addBan(targetName,"Banned by "+player.getName(),null,player.getName());
                                Player online=target.getPlayer();if(online!=null)online.kickPlayer(ChatColor.RED+"You are banned from this server.");
                                logActivity(player,"BAN",targetName);
                            }
                        }
                        case "WHITELIST" -> {
                            boolean add=!target.isWhitelisted();target.setWhitelisted(add);
                            logActivity(player,"WHITELIST",accountName(target)+" "+(add?"added":"removed"));
                        }
                        case "TP" -> {Player online=target.getPlayer();if(online!=null){player.teleport(online.getLocation());logActivity(player,"TELEPORT","Teleported to "+online.getName());}}
                        case "BRING" -> {Player online=target.getPlayer();if(online!=null){online.teleport(player.getLocation());logActivity(player,"BRING PLAYER",online.getName()+" to "+player.getName());}}
                        case "INFO" -> {PlayerRecord r=record(target.getUniqueId());long total=r.totalPlayMillis+(r.sessionStart>0?Math.max(0,System.currentTimeMillis()-r.sessionStart):0);player.sendMessage(PREFIX+ChatColor.AQUA+accountName(target)+" | first join: "+date(r.firstJoin)+" | last join: "+date(r.lastJoin)+" | playtime: "+duration(total)+" | deaths: "+r.deaths+" | kills: "+r.kills);}
                        default -> { return; }
                    }
                }
                default -> { return; }
            }
            if (parts[1].endsWith("_PROMPT")) return;
            bridge.sendTo(player,"NOTICE\tAction completed");
            if (bridge.isConnected(player)) {
                String refresh = switch (action) {
                    case "CHAIN_CREATE_PROMPT","CHAIN_SELECT","CHAIN_RUN_SELECTED","CHAIN_RUN","CHAIN_DELETE" -> "CHAINS";
                    case "CHAIN_EDIT","CHAIN_ADD_PROMPT","CHAIN_DELAY_PROMPT","CHAIN_RENAME_PROMPT","CHAIN_STEP_REMOVE" -> "CHAIN_EDITOR";
                    case "CUSTOM_CREATE_PROMPT","CUSTOM_EDIT_PROMPT","CUSTOM_TOGGLE","CUSTOM_DELETE","CUSTOM_RUN","ABUSE" -> "ABUSE";
                    case "ACCOUNT" -> "PLAYER-" + parts[2];
                    default -> "DAILY";
                };
                bridge.sendTo(player,"REFRESH\t"+refresh);
            }
        } catch (RuntimeException ex) {
            getLogger().warning("Rejected/failed companion UI action from "+player.getName()+": "+ex.getMessage());
            bridge.sendTo(player,"ERROR\tACTION_FAILED");
        }
    }

    @EventHandler
    public void onBridgeClientQuit(PlayerQuitEvent event) {
        if (bridge != null) bridge.forget(event.getPlayer());
    }

    private void openPanel(Player player) {
        if (bridge == null || !bridge.open(player, () -> openMain(player))) {
            return;
        }
    }

    @Override public boolean onCommand(CommandSender s,Command cmd,String label,String[] args) {
        if(!allowed(s))return true;
        if(args.length==0){if(s instanceof Player p)openPanel(p);else s.sendMessage("/ap <open|create|list|run>");return true;}
        if(args[0].equalsIgnoreCase("open")&&s instanceof Player p){openPanel(p);return true;}
        if(args[0].equalsIgnoreCase("create")&&args.length>1&&s instanceof Player p){String n=clean(args[1]);if(n.isEmpty())return true;profile(p.getUniqueId()).chains.putIfAbsent(n,new Chain(n));saveProfile(p.getUniqueId());openEditor(p,n);return true;}
        if(args[0].equalsIgnoreCase("list")&&s instanceof Player p){openChains(p,0);return true;}
        if(args[0].equalsIgnoreCase("run")&&args.length>1&&s instanceof Player p){Chain c=profile(p.getUniqueId()).chains.get(clean(args[1]));if(c!=null)execute(p,c);return true;}
        if(args[0].equalsIgnoreCase("fixgod")&&args.length>1){if(args[1].equalsIgnoreCase("all")){int fixed=0;for(Player target:Bukkit.getOnlinePlayers()){if(target.isInvulnerable()){target.setInvulnerable(false);target.sendMessage(PREFIX+ChatColor.GREEN+"Your accidental invulnerability has been cleared.");fixed++;}}s.sendMessage(PREFIX+ChatColor.GREEN+"God mode repair complete. Fixed "+fixed+" player(s), including OPs.");if(s instanceof Player admin)logActivity(admin,"GOD MODE REPAIR","Command fixed "+fixed+" online non-OP player(s).");return true;}Player target=Bukkit.getPlayerExact(args[1]);if(target==null){s.sendMessage(PREFIX+ChatColor.RED+"That player is not online.");return true;}if(target.isOp()){s.sendMessage(PREFIX+ChatColor.RED+"Skipped "+target.getName()+" because they are OP.");return true;}target.setInvulnerable(false);target.sendMessage(PREFIX+ChatColor.GREEN+"Your accidental invulnerability has been cleared.");s.sendMessage(PREFIX+ChatColor.GREEN+"Cleared invulnerability for "+target.getName()+".");if(s instanceof Player admin)logActivity(admin,"GOD MODE REPAIR","Fixed "+target.getName()+".");return true;}
        s.sendMessage(PREFIX+"Use /ap, /ap list, /ap create <name>, /ap run <name>, /ap fixgod <player|all>");return true;
    }
    @EventHandler public void onClick(InventoryClickEvent e) {
        String title=e.getView().getTitle(); boolean known=title.equals(MAIN)||title.startsWith(ACCOUNT_LIST+" ")||title.equals(ACCOUNT_DETAIL)||title.equals(ACCOUNT_INFO)||title.startsWith(CHAINS+" ")||title.startsWith(EDITOR+" | ")||title.equals(ChatColor.DARK_PURPLE+"✦ ADMIN ABUSE")||title.equals(ABUSE_YOURS)||title.equals(ABUSE_SHARED)||title.equals(ABUSE_DETAIL)||title.equals(DAILY_USE)||title.equals(DAILY_TP)||title.equals(DAILY_WEATHER)||title.equals(DAILY_TIME)||title.equals(DAILY_RULES)||title.equals(WAYPOINTS)||title.startsWith(ACTIVITY_LOG+" "); if(!known)return;
        e.setCancelled(true); if(!(e.getWhoClicked() instanceof Player p)||!allowed(p)||e.getCurrentItem()==null||!e.getCurrentItem().hasItemMeta())return;
        if(e.getClickedInventory()!=e.getView().getTopInventory())return;
        String name=ChatColor.stripColor(e.getCurrentItem().getItemMeta().getDisplayName()); if(name==null)return;
        UUID id=p.getUniqueId();
        if(title.equals(MAIN)){
            switch(name){case "ADMIN ABUSE":openAbuse(p);break;case "COMMAND CHAINS":openChains(p,0);break;case "DAILY USE":openDailyUse(p);break;case "MY PROFILE":p.sendMessage(PREFIX+"Your profile is stored separately from other admins.");break;case "CLOSE":p.closeInventory();break;}return;
        }
        if(title.equals(DAILY_USE)){if(name.equals("BACK")){openMain(p);return;}if(name.equals("TP")){openDailyTp(p);return;}if(name.equals("WEATHER")){openDailyWeather(p);return;}if(name.equals("TIME")){openDailyTime(p);return;}if(name.equals("IMPORTANT GAMERULES")){openDailyRules(p);return;}if(name.equals("ACCOUNT MANAGEMENT")){openAccountList(p,0);return;}if(name.equals("ACTIVITY LOG")){openActivityLog(p,0);return;}if(name.equals("REPAIR GOD MODE")){int fixed=0;for(Player target:Bukkit.getOnlinePlayers()){if(target.isOp())continue;if(target.isInvulnerable()){target.setInvulnerable(false);target.sendMessage(PREFIX+ChatColor.GREEN+"Your accidental invulnerability has been cleared.");fixed++;}}logActivity(p,"GOD MODE REPAIR","Cleared invulnerability from "+fixed+" online player(s), including OPs.");p.sendMessage(PREFIX+ChatColor.GREEN+"God mode repair complete. Fixed "+fixed+" player(s); OP players skipped.");openDailyUse(p);return;}return;}
        if(title.startsWith(ACCOUNT_LIST+" ")){
            int page=accountPages.getOrDefault(id,0);if(name.equals("BACK")){openDailyUse(p);return;}if(name.equals("PREVIOUS")){openAccountList(p,page-1);return;}if(name.equals("NEXT")){openAccountList(p,page+1);return;}UUID target=accountSlots.getOrDefault(id,Collections.emptyMap()).get(e.getSlot());if(target!=null){selectedAccounts.put(id,target);openAccountDetail(p);}return;
        }
        if(title.equals(ACCOUNT_DETAIL)){
            OfflinePlayer target=selectedAccount(p);if(target==null){openAccountList(p,0);return;}if(name.equals("BACK")){openAccountList(p,accountPages.getOrDefault(id,0));return;}
            if(name.equals("KICK")){Player online=target.getPlayer();if(online!=null){online.kickPlayer(ChatColor.RED+"Kicked by an administrator.");logActivity(p,"KICK",target.getName());p.sendMessage(PREFIX+ChatColor.YELLOW+"Kicked "+target.getName()+".");}else p.sendMessage(PREFIX+ChatColor.RED+"That player is offline.");openAccountDetail(p);return;}
            if(name.equals("BAN")||name.equals("UNBAN")){toggleBan(p,target);return;}if(name.equals("MUTE")||name.equals("UNMUTE")){toggleMute(p,target);return;}if(name.equals("WHITELIST")||name.equals("REMOVE WHITELIST")){toggleWhitelist(p,target);return;}if(name.equals("ACCOUNT INFO")){openAccountInfo(p);return;}
            if(name.equals("TELEPORT TO PLAYER")){Player online=target.getPlayer();if(online!=null){p.teleport(online.getLocation());logActivity(p,"TELEPORT","Teleported to "+target.getName());p.sendMessage(PREFIX+ChatColor.GREEN+"Teleported to "+target.getName()+".");}else p.sendMessage(PREFIX+ChatColor.RED+"That player is offline.");openAccountDetail(p);return;}return;
        }
        if(title.equals(ACCOUNT_INFO)){if(name.equals("BACK")){openAccountDetail(p);return;}return;}
        if(title.startsWith(ACTIVITY_LOG+" ")){
            int page=activityLogPages.getOrDefault(id,0);if(name.equals("BACK")){openDailyUse(p);return;}if(name.equals("PREVIOUS")){openActivityLog(p,page-1);return;}if(name.equals("NEXT")){openActivityLog(p,page+1);return;}return;
        }
        if(title.equals(DAILY_WEATHER)){if(name.equals("BACK")){openDailyUse(p);return;}if(name.equals("RAIN")||name.equals("THUNDER")||name.equals("CLEAR")){setServerWeather(name);logActivity(p,"WEATHER",name+" in all server worlds");p.sendMessage(PREFIX+ChatColor.GREEN+"Weather set to "+name.toLowerCase(Locale.ROOT)+" in all server worlds.");openDailyWeather(p);return;}return;}
        if(title.equals(DAILY_TIME)){if(name.equals("BACK")){openDailyUse(p);return;}long time=switch(name){case "DAWN"->0L;case "DAY"->1000L;case "NOON"->6000L;case "AFTERNOON"->9000L;case "EVENING"->12000L;case "NIGHT"->13000L;case "MIDNIGHT"->18000L;default->-1L;};if(time>=0){setServerTime(time);logActivity(p,"TIME",name+" in all server worlds");p.sendMessage(PREFIX+ChatColor.GREEN+"Time set to "+name.toLowerCase(Locale.ROOT)+" in all server worlds.");openDailyTime(p);}return;}
        if(title.equals(DAILY_RULES)){if(name.equals("BACK")){openDailyUse(p);return;}for(RuleEntry entry:IMPORTANT_RULES)if(name.equals(entry.name)){toggleRule(p,entry);return;}return;}
        if(title.equals(DAILY_TP)){
            if(name.equals("BACK")){openDailyUse(p);return;}if(name.equals("RUN TP")){runDailyTp(p);return;}
            if(name.equals("SET COORDINATES")){ask(p,"tpcoords","Enter destination as: world x y z");return;}
            if(name.equals("SAVE COORDINATES")){ask(p,"savewaypoint-name","Enter a name for this shared waypoint:");return;}
            if(name.equals("WAYPOINTS")){openWaypoints(p,0);return;}
            if(name.equals("SAVE CURRENT LOCATION")){ask(p,"savewaypoint-current-name","Enter a name for this shared waypoint:");return;}
            if(e.getSlot()==4){int pages=Math.max(1,(Bukkit.getOnlinePlayers().size()+fromHeadSlots().length-1)/fromHeadSlots().length);int page=fromPlayerPages.getOrDefault(id,0)+(e.isRightClick()?-1:1);fromPlayerPages.put(id,Math.floorMod(page,pages));openDailyTp(p);return;}
            if(e.getSlot()==26){int pages=Math.max(1,(Bukkit.getOnlinePlayers().size()+toHeadSlots().length-1)/toHeadSlots().length);int page=toPlayerPages.getOrDefault(id,0)+(e.isRightClick()?-1:1);toPlayerPages.put(id,Math.floorMod(page,pages));openDailyTp(p);return;}
            UUID fuid=fromSlots.getOrDefault(id,Collections.emptyMap()).get(e.getSlot());
            if(fuid!=null&&e.isLeftClick()){Set<UUID> set=tpFrom.computeIfAbsent(id,k->new LinkedHashSet<>());if(e.isShiftClick()){if(!set.add(fuid))set.remove(fuid);}else{set.clear();set.add(fuid);}openDailyTp(p);return;}
            UUID tuid=toSlots.getOrDefault(id,Collections.emptyMap()).get(e.getSlot());
            if(tuid!=null&&e.isLeftClick()){tpTo.put(id,tuid);tpCoords.remove(id);tpWaypoint.remove(id);openDailyTp(p);return;}return;
        }
        if(title.equals(WAYPOINTS)){
            if(e.getSlot()==20){int pages=Math.max(1,(Bukkit.getOnlinePlayers().size()+fromHeadSlots().length-1)/fromHeadSlots().length);int page=fromPlayerPages.getOrDefault(id,0)+(e.isRightClick()?-1:1);fromPlayerPages.put(id,Math.floorMod(page,pages));openWaypoints(p,waypointPages.getOrDefault(id,0));return;}
            if(e.getSlot()==24){int pages=Math.max(1,(waypoints.size()+toHeadSlots().length-1)/toHeadSlots().length);int page=waypointPages.getOrDefault(id,0)+(e.isRightClick()?-1:1);openWaypoints(p,Math.floorMod(page,pages));return;}
            if(name.equals("BACK TO TP")){openDailyTp(p);return;}if(name.equals("PREVIOUS")){openWaypoints(p,waypointPages.getOrDefault(id,0)-1);return;}if(name.equals("NEXT")){openWaypoints(p,waypointPages.getOrDefault(id,0)+1);return;}if(name.equals("RUN TP")){runDailyTp(p);return;}
            UUID fuid=fromSlots.getOrDefault(id,Collections.emptyMap()).get(e.getSlot());
            if(fuid!=null&&e.isLeftClick()){Set<UUID> set=tpFrom.computeIfAbsent(id,k->new LinkedHashSet<>());if(e.isShiftClick()){if(!set.add(fuid))set.remove(fuid);}else{set.clear();set.add(fuid);}openWaypoints(p,waypointPages.getOrDefault(id,0));return;}
            String wid=waypointSlots.getOrDefault(id,Collections.emptyMap()).get(e.getSlot());if(wid!=null&&e.isLeftClick()){tpWaypoint.put(id,wid);tpCoords.remove(id);tpTo.remove(id);openWaypoints(p,waypointPages.getOrDefault(id,0));return;}return;
        }
        if(title.equals(ChatColor.DARK_PURPLE+"✦ ADMIN ABUSE")){
            if(Arrays.asList("THUNDER CALL","LAUNCH","INFERNO","RANDOM TP").contains(name))logActivity(p,"ADMIN ABUSE",name);
            switch(name){case "BACK":openMain(p);break;case "YOUR COMMANDS":openAbuseList(p,false);break;case "SHARED COMMANDS":openAbuseList(p,true);break;case "THUNDER CALL":p.getWorld().strikeLightningEffect(p.getTargetBlockExact(64)==null?p.getLocation():p.getTargetBlockExact(64).getLocation());break;case "LAUNCH":p.setVelocity(p.getVelocity().setY(2.2));break;case "INFERNO":p.getWorld().spawnParticle(org.bukkit.Particle.FLAME,p.getLocation(),100,2,1,2,0.04);p.getWorld().playSound(p.getLocation(),org.bukkit.Sound.ENTITY_BLAZE_SHOOT,1,0.7f);break;case "RANDOM TP":{var l=p.getLocation();var r=l.clone().add((Math.random()-.5)*24,0,(Math.random()-.5)*24);r.setY(p.getWorld().getHighestBlockYAt(r)+1);if(p.getWorld().getBlockAt(r).isPassable())p.teleport(r);break;}}return;
        }
        if(title.equals(ABUSE_YOURS)||title.equals(ABUSE_SHARED)){
            boolean shared=title.equals(ABUSE_SHARED);if(name.equals("BACK")){openAbuse(p);return;}
            if(name.equals("CREATE COMMAND")&&!shared){ask(p,"newabuse-name","Enter a name for your new command:");return;}
            if(name.equals("NO COMMANDS YET"))return;
            for(AbuseCommand c:abuseCommands.values()){if(shared?!c.shared:!p.getUniqueId().equals(c.owner))continue;String display=ChatColor.stripColor((shared?ChatColor.AQUA:ChatColor.GREEN)+c.name);if(display.equals(name)){openAbuseCommand(p,c.id);return;}}return;
        }
        if(title.equals(ABUSE_DETAIL)){
            String key=selectedAbuseCommands.get(id);AbuseCommand c=key==null?null:abuseCommands.get(key);if(c==null){openAbuseList(p,false);return;}
            if(name.equals("BACK")){openAbuseList(p,c.shared);return;}
            if(name.equals("RUN COMMAND")){Bukkit.dispatchCommand(Bukkit.getConsoleSender(),c.command);logActivity(p,"CUSTOM COMMAND","Ran "+c.name+" (/"+c.command+")");p.sendMessage(PREFIX+ChatColor.GREEN+"Executed "+c.name+".");return;}
            if(!canManageAbuse(p,c))return;
            if(name.equals("MAKE PRIVATE")){c.shared=false;saveAbuseCommands();logActivity(p,"CUSTOM COMMAND","Made "+c.name+" private");openAbuseCommand(p,key);return;}
            if(name.equals("MAKE SHARED")){c.shared=true;saveAbuseCommands();logActivity(p,"CUSTOM COMMAND","Made "+c.name+" shared");openAbuseCommand(p,key);return;}
            if(name.equals("EDIT COMMAND")){ask(p,"editabuse:"+key,"Enter the updated command (without the leading slash):");return;}
            if(name.equals("DELETE COMMAND")){abuseCommands.remove(key);saveAbuseCommands();logActivity(p,"CUSTOM COMMAND","Deleted "+c.name);p.sendMessage(PREFIX+ChatColor.RED+"Command deleted.");openAbuseList(p,false);return;}return;
        }
        if(title.startsWith(CHAINS)){
            int page=listPages.getOrDefault(id,0);if(name.equals("BACK")){openMain(p);return;}if(name.equals("CHAIN BUILDER")){ask(p,"newchain","Enter a name for your new chain:");return;}
            if(name.equals("PREVIOUS")){openChains(p,page-1);return;}if(name.equals("NEXT")){openChains(p,page+1);return;}
            Profile pr=profile(id);String chainName=name;
            if(pr.chains.containsKey(chainName)){if(e.isShiftClick()&&e.isRightClick()){pr.chains.remove(chainName);saveProfile(id);openChains(p,page);}else if(e.isRightClick()){editingChain.put(id,chainName);openEditor(p,chainName);}else execute(p,pr.chains.get(chainName));}
            return;
        }
        if(title.startsWith(EDITOR)){
            String chainName=title.substring((EDITOR+" | ").length());Chain c=profile(id).chains.get(chainName);if(c==null)return;
            if(name.equals("BACK")){openChains(p,0);return;}
            if(name.equals("ADD COMMAND")){ask(p,"add:"+chainName,"Enter the command to append (without needing a slash):");return;}
            if(name.equals("SET NEXT DELAY")){ask(p,"delay:"+chainName,"Enter delay in ticks for the next step:");return;}
            if(name.equals("RUN CHAIN")){logActivity(p,"COMMAND CHAIN","Ran "+c.name);execute(p,c);return;}
            if(name.equals("RENAME CHAIN")){ask(p,"rename:"+chainName,"Enter the new chain name:");return;}
            if(name.startsWith("STEP ")){try{int idx=Integer.parseInt(name.substring(5))-1;if(idx>=0&&idx<c.steps.size()){if(e.isRightClick()){c.steps.remove(idx);}else if(e.isShiftClick()&&idx>0){Collections.swap(c.steps,idx,idx-1);}else{return;}saveProfile(id);openEditor(p,chainName);}}catch(NumberFormatException ignored){}}
        }
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){if(args.length==1)return Arrays.asList("open","list","create","run");return Collections.emptyList();}
}