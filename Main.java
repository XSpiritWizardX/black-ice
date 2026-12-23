import javax.swing.*;
import javax.sound.sampled.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Random;
import javax.imageio.ImageIO;

public class Main extends JPanel {
    static final int W = 720, H = 760, Y = 305;
    static final Color INK = new Color(14, 20, 38), RED = new Color(182, 19, 51),
            GOLD = new Color(255, 211, 99), MINT = new Color(119, 255, 211);
    static final String[] monsters = {"demon-deer", "yeti-handdrawn",
        "Forsaken Snowman Pixel Sprite-4", "Creeping Pixel Horror Crawler-5",
        "Red-Eyed Pixel Shadow Monster-3", "Frostbound Wendigo Sprite-2",
        "Pixel Art Horned Yeti Sprite-1", "Pixel Ice Golem with Purple Crystals-6",
        "mountain_devourer"};
    static final String[] hazards = {"snow_pine","cursed_tree","corrupted_boulder",
        "dead_tree","crimson_crystals","bloody_stump","bloodstained_rocks","bloody_log"};
    static final String[] scenery = {"blood_trail","antler_skull","skeletal_remains",
        "cracked_bloody_ice","blood_pool","broken_snowman","cursed_banner",
        "cursed_signpost","bloodstained_fence","bloody_flag","snow_rocks","ski_tracks"};
    final java.util.Map<String, BufferedImage> art = new java.util.HashMap<>();
    final Random random = new Random();
    final boolean[] keys = new boolean[512];
    enum Mode { TITLE, RUN, PAUSE, LOST, WON }
    Mode mode = Mode.TITLE;

    static final String LANCE="lance", FROST="frost", SCATTER="scatter", SNOW="snow";
    static final Color SCATTER_BLUE=new Color(142,230,255);
    static final int SCATTER_LIFETIME=15;
    String starter=SNOW;
    static final Color ICE_BLUE=new Color(183,215,255);
    String weapon;
    int weaponTime;
    static final int STORM_WARNING=120, STORM_LENGTH=210, FIRST_WHITEOUT_METER=10_001;
    static final int WHITEOUT_INTERVAL_METERS=2_500;
    int nextStorm, stormClock;
    static int snowDensity(int meters) { return 95+(int)(Math.min(1600,meters)*.13); }
    void stepWeather() {
        if(stormClock>0) {
            if(--stormClock==0) nextStorm+=WHITEOUT_INTERVAL_METERS;
        } else if(scroll/10>=nextStorm) stormClock=STORM_WARNING+STORM_LENGTH;
    }
    double stormStrength() {
        if(stormClock<=0 || stormClock>STORM_LENGTH) return 0;
        return Math.min(1,Math.min((STORM_LENGTH-stormClock)/35.0,stormClock/35.0));
    }
    static boolean isWeapon(String name) { return LANCE.equals(name)||FROST.equals(name); }
    static Color weaponColor(String name) { return LANCE.equals(name)?MINT:ICE_BLUE; }
    static class Entity {
        String name;
        double x, y, vx, vy;
        int hp, age, hit, frozen, maxHp, attack, clock;
        double anchor, lock;
        boolean elite, scatter;
        String bossName;
        java.util.Set<Entity> pierced;
        Entity(String name, double x, double y) {
            this.name = name;
            this.x = x;
            this.y = y;
        }
        double distance(double a, double b) { return Math.hypot(x-a, y-b); }
        boolean boss() { return elite || name.equals("mountain_devourer"); }
    }
    final ArrayList<Entity> foes = new ArrayList<>(), balls = new ArrayList<>(),
        course = new ArrayList<>(), flakes = new ArrayList<>(), trail = new ArrayList<>();
    static final int STAGE_COUNT=11, BOSS_Y=195;
    static final String[] BOSS_NAMES={"Mountain Devourer","Frostbound Wendigo","Glacial Golem","Corrupted Yeti"},
        ATTACKS={"ICE SHARDS","DEVOURER CHARGE","FALLING ICE"};
    static final int[] BOSS_TYPES={8,5,7,6};
    static int stageGate(int i) { return 10_000+2_500*i; }
    static int stageBonus(int i) { return 100+50*i; }
    static int bossCount(int i) { return Math.min(4,1+i/3); }
    int campaignStage, clearTicks, clearBonus, arenaPeriod, arenaDamage;
    boolean campaignArena;
    double arenaPlayerX=360;
    final ArrayList<Entity> enemyBolts=new ArrayList<>();
    double playerX() { return campaignArena?arenaPlayerX:player; }
    final int player=W/2;
    double drift, cameraX;
    int ticks, scroll, lives, kills, best, shield, boost, cooldown, nextRow, nextBoss, warning;
    int mouseX, mouseY;
    boolean aiming;
    enum Upgrade {
        SPEED("Ski speed", "+12% turning speed", 5),
        SLOW("Deep freeze", "-6% monster speed", 8),
        POWER("Heavy snow", "+1 projectile damage", 12),
        FIRE("Rapid fire", "-1 frame between shots", 7),
        MAGNET("Coin magnet", "+16 px pickup range", 4),
        HEALTH("Extra health", "+1 starting and maximum life", 40),
        TRIPLE("Triple shot", "Three-way volley every 5 shots", 12),
        VELOCITY("Ice darts", "+2 projectile speed", 5),
        BLAST("Snow bombs", "+20 px splash radius", 10),
        GUARD("Frost armor", "+0.5s protection after hits", 6);

        final String title, effect;
        final int cost;
        Upgrade(String title, String effect, int cost) {
            this.title=title; this.effect=effect; this.cost=cost;
        }
    }
    static final int MAX_LEVEL=10;
    final int[] levels=new int[Upgrade.values().length];
    static final Path SAVE_FILE=(Files.isDirectory(Path.of("final_project/images"))
            ? Path.of("final_project") : Path.of(".")).resolve("players.txt");
    static final String HEADER="# Leaderboard by best distance (meters), highest first. * marks the active player.\n"
            + "# Active|Player|BestMeters|Coins|SkiSpeed|DeepFreeze|HeavySnow|RapidFire|CoinMagnet|Health|TripleShot|IceDarts|SnowBombs|FrostArmor|Starter\n";
    record Profile(String name,int best,int coins,int[] levels,String starter) {
        Profile(String name,int best,int coins,int[] levels) { this(name,best,coins,levels,SNOW); }
        public String toString() { return name+"    "+best+" m    "+coins+" coins"; }
    }
    final ArrayList<Profile> players=new ArrayList<>();
    String username="Player";
    boolean invalidFile;
    int coins, volleys, shopPage;
    int maxHealth() { return 3+rank(Upgrade.HEALTH); }
    static int tripleSpread(int rank,int volley) {
        if(rank<=0) return 0;
        int first=volley%Math.max(1,6-rank)==0?1:0;
        int second=rank>5 && volley%(11-rank)==0?1:0;
        return first+second;
    }
    static int coinRadius(int rank) { return 72+16*rank; }
    static int enemyLimit(int level) { return 9+2*level; }
    static int enemyInterval(int level) { return Math.max(12,42-3*level); }
    static int killReward(boolean boss) { return boss?8:1; }
    boolean shop, rewardReady, doubleDamage, saveFailed;
    long adStart;
    static final long AD_DURATION=30_000_000_000L;

    int rank(Upgrade u) { return levels[u.ordinal()]; }
    int price(Upgrade u) { return (int)Math.round(u.cost*Math.pow(1.5,rank(u))); }

    boolean validName(String name) {
        return name.matches("[A-Za-z0-9 _-]{1,16}") && !name.isBlank();
    }

    void select(Profile profile) {
        if(!username.equals(profile.name)) rewardReady=false;
        username=profile.name;
        coins=profile.coins;
        best=profile.best;
        System.arraycopy(profile.levels,0,levels,0,levels.length);
        starter=SCATTER.equals(profile.starter)?SCATTER:SNOW;
    }

    void loadProgress() {
        try {
            Profile active=null;
            if(Files.exists(SAVE_FILE)) for(String line:Files.readAllLines(SAVE_FILE)) {
                if(line.isBlank() || line.startsWith("#")) continue;
                String[] fields=line.split("[|]",-1);
                if((fields.length!=9 && fields.length!=4+levels.length && fields.length!=5+levels.length) || !validName(fields[1])
                        || players.stream().anyMatch(p->p.name.equalsIgnoreCase(fields[1])))
                    throw new IOException("Invalid player row");
                int[] ranks=new int[levels.length];
                for(int i=0;i<Math.min(levels.length,fields.length-4);i++) {
                    ranks[i]=Integer.parseInt(fields[4+i]);
                    if(ranks[i]<0 || ranks[i]>MAX_LEVEL) throw new IOException("Invalid upgrade");
                }
                String selected=fields.length==5+levels.length?fields[4+levels.length]:SNOW;
                if(!SNOW.equals(selected) && !SCATTER.equals(selected)) throw new IOException("Invalid starter");
                Profile profile=new Profile(fields[1],Integer.parseInt(fields[2]),Integer.parseInt(fields[3]),ranks,selected);
                if(profile.best<0 || profile.coins<0) throw new IOException("Negative player value");
                players.add(profile);
                if(fields[0].equals("*")) active=profile;
            }
            if(!players.isEmpty()) {
                select(active==null ? players.get(0) : active);
                return;
            }
            // Import the previous single-player save only when no text profiles exist.
            String[] old=java.util.prefs.Preferences.userRoot().node("black-ice/v1")
                    .get("progress","").split(",");
            if(old.length==6) {
                coins=Math.max(0,Integer.parseInt(old[0]));
                for(int i=0;i<old.length-1;i++)
                    levels[i]=Math.max(0,Math.min(MAX_LEVEL,Integer.parseInt(old[i+1])));
            }
            saveProgress();
        } catch(IOException | NumberFormatException ex) {
            invalidFile=saveFailed=true;
            System.err.println("Cannot load "+SAVE_FILE+" - "+ex);
        }
    }

    void saveProgress() {
        if(invalidFile) return;
        players.removeIf(p->p.name.equals(username));
        players.add(new Profile(username,best,coins,levels.clone(),starter));
        players.sort(java.util.Comparator.comparingInt(Profile::best).reversed()
                .thenComparing(Profile::name,String.CASE_INSENSITIVE_ORDER));
        StringBuilder data=new StringBuilder(HEADER);
        for(Profile p:players) {
            data.append(p.name.equals(username)?"*|":"-|").append(p.name).append('|')
                .append(p.best).append('|').append(p.coins);
            for(int rank:p.levels) data.append('|').append(rank);
            data.append('|').append(p.starter).append('\n');
        }
        try {
            Path temp=Files.createTempFile(SAVE_FILE.getParent(),"players-", ".tmp");
            try {
                Files.writeString(temp,data);
                try {
                    Files.move(temp,SAVE_FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                } catch(AtomicMoveNotSupportedException ex) {
                    Files.move(temp,SAVE_FILE,StandardCopyOption.REPLACE_EXISTING);
                }
            } finally { Files.deleteIfExists(temp); }
            saveFailed=false;
        } catch(IOException ex) {
            saveFailed=true;
            System.err.println("Cannot save "+SAVE_FILE+" - "+ex);
        }
    }

    void showPlayers() {
        if(invalidFile) {
            JOptionPane.showMessageDialog(this,"Check players.txt and restart. Saving is disabled to protect your file.");
            return;
        }
        JList<Profile> list=new JList<>(players.toArray(Profile[]::new));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        for(Profile p:players) if(p.name.equals(username)) list.setSelectedValue(p,true);
        int action=JOptionPane.showOptionDialog(this,new JScrollPane(list),"Leaderboard by best distance",
                JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,
                new String[]{"Play as selected","New player","Back"},"Back");
        if(action==0 && list.getSelectedValue()!=null) select(list.getSelectedValue());
        else if(action==1) {
            String input=JOptionPane.showInputDialog(this,"New player name (1-16 letters, digits, spaces, _ or -)");
            if(input==null) return;
            String name=input.trim();
            if(!validName(name) || players.stream().anyMatch(p->p.name.equalsIgnoreCase(name))) {
                JOptionPane.showMessageDialog(this,"Choose a valid, unused name.");
                return;
            }
            select(new Profile(name,0,0,new int[levels.length]));
        } else return;
        saveProgress();
    }

    void startRun() {
        reset();
        doubleDamage=rewardReady;
        rewardReady=false;
        mode=Mode.RUN;
        audio.effect("demon_growl");
    }

    void menu() {
        if(mode==Mode.PAUSE) saveProgress();
        adStart=0;
        shop=false;
        aiming=false;
        mode=Mode.TITLE;
    }

    static final Rectangle USERS=new Rectangle(70,48,330,39), PLAY=new Rectangle(70,581,280,46),
        STORE=new Rectangle(370,581,280,46), AD=new Rectangle(70,636,580,48),
        BACK=new Rectangle(220,634,280,50), MENU=new Rectangle(220,475,280,48);

    static final Rectangle START_SNOW=new Rectangle(70,474,280,46), START_SCATTER=new Rectangle(370,474,280,46);
    static final Rectangle PAGE=new Rectangle(385,634,270,50), SHOP_BACK=new Rectangle(65,634,270,50);
    Rectangle buyButton(Upgrade u) { return new Rectangle(484,166+(u.ordinal()%5)*88,156,54); }

    void menuClick(double x,double y) {
        if(mode!=Mode.TITLE) {
            if(MENU.contains(x,y)) menu();
        } else if(adStart!=0) {
            if(BACK.contains(x,y)) adStart=0;
        } else if(shop) {
            if(SHOP_BACK.contains(x,y)) shop=false;
            if(PAGE.contains(x,y)) shopPage=1-shopPage;
            for(Upgrade u:Upgrade.values()) {
                if(u.ordinal()/5!=shopPage) continue;
                if(buyButton(u).contains(x,y) && rank(u)<MAX_LEVEL && coins>=price(u)) {
                    coins-=price(u);
                    levels[u.ordinal()]++;
                    saveProgress();
                    audio.effect("checkpoint");
                }
            }
        } else if(USERS.contains(x,y)) showPlayers();
        else if(MULTI.contains(x,y)) {
            arena=Arena.choose(this);
            requestFocusInWindow();
        }
        else if(START_SNOW.contains(x,y) || START_SCATTER.contains(x,y)) {
            starter=START_SCATTER.contains(x,y)?SCATTER:SNOW; saveProgress();
        }
        else if(PLAY.contains(x,y)) startRun();
        else if(STORE.contains(x,y)) { shop=true; shopPage=0; }
        else if(AD.contains(x,y) && !rewardReady) adStart=System.nanoTime();
    }
    Arena arena;
    static final Rectangle MULTI=new Rectangle(70,530,580,43);
    int lastDirection;
    final Audio audio = new Audio();

    // Load and control clips on one background thread so Swing stays responsive.
    static class Audio {
        final java.util.concurrent.ExecutorService worker =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "Game audio");
                thread.setDaemon(true);
                return thread;
            });
        final java.util.Map<String, Clip> clips = new java.util.HashMap<>();
        final String[] loops = new String[3];
        boolean paused;

        // Use one Windows audio session under WSL, independent of WSLg's PulseAudio server.
        final boolean windowsHost = System.getenv("WSL_DISTRO_NAME") != null
                && AudioSystem.getMixerInfo().length == 0;
        PrintWriter commands;
        String root;
        boolean unavailable;

        static final String PLAYER = """
            $ErrorActionPreference = 'Stop'
            Add-Type -Name Audio -Namespace Game -MemberDefinition '[System.Runtime.InteropServices.DllImport("winmm.dll", CharSet=System.Runtime.InteropServices.CharSet.Unicode)] public static extern int mciSendString(string cmd, System.Text.StringBuilder result, int size, System.IntPtr hwnd);'
            while ($null -ne ($cmd = [Console]::ReadLine())) {
                $result = New-Object Text.StringBuilder 256
                $code = [Game.Audio]::mciSendString($cmd,$result,256,[IntPtr]::Zero)
                if ($code -ne 0) {
                    [Console]::Error.WriteLine("Windows audio error $code on $cmd")
                    break
                }
            }
            """;

        final java.util.Set<String> opened = new java.util.HashSet<>();

        void startWindowsAudio() throws IOException {
            File folder = audioFolder();
            Process path = new ProcessBuilder("wslpath", "-w", folder.getCanonicalPath()).start();
            try (BufferedReader reader = path.inputReader()) {
                root = reader.readLine();
                if (root == null) throw new IOException("Cannot resolve Windows audio folder");
            }
            Process host = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-Command", PLAYER).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            commands = new PrintWriter(host.getOutputStream(), true);
            // Closing stdin also releases all Windows audio devices on game exit.
            try {
                Runtime.getRuntime().addShutdownHook(new Thread(commands::close));
            } catch (IllegalStateException exiting) {
                commands.close();
                unavailable=true;
            }
        }

        void windowsCommand(String command) {
            if (unavailable) return;
            try {
                commands.println(command);
                if (commands.checkError()) throw new IOException("Windows audio session ended");
            } catch (IOException ex) {
                unavailable = true;
                System.err.println("Audio disabled: " + ex.getMessage());
            }
        }

        String alias(String name) { return name.replace('/', '_'); }

        void playWindows(String name, boolean repeat) {
            if (unavailable) return;
            String id = alias(name);
            if (opened.add(name)) {
                try {
                    if (commands == null) startWindowsAudio();
                } catch (IOException ex) {
                    unavailable = true;
                    System.err.println("Audio disabled: " + ex.getMessage());
                    return;
                }
                String file = root + "\\" + name.replace('/', '\\') + ".wav";
                windowsCommand("open " + (char)34 + file + (char)34 + " type mpegvideo alias " + id);
                int volume = name.endsWith("_loop") ? 200 : name.startsWith("music/") ? 350 : 630;
                windowsCommand("setaudio " + id + " volume to " + volume);
            }
            windowsCommand("play " + id + " from 0" + (repeat ? " repeat" : ""));
        }

        File audioFolder() {
            File folder = new File("corrupted_descent_audio");
            return folder.isDirectory() ? folder : new File("final_project", folder.getPath());
        }

        File audioFile(String name) {
            return new File(audioFolder(),name+".wav");
        }

        Clip open(String name) {
            if (clips.containsKey(name)) return clips.get(name);
            String path = "corrupted_descent_audio/" + name + ".wav";
            File file = audioFile(name);
            Clip clip = null;
            try {
                java.net.URL url = file.exists() ? file.toURI().toURL() : Main.class.getResource("/" + path);
                if (url == null) throw new FileNotFoundException(path);
                try (AudioInputStream in = AudioSystem.getAudioInputStream(url)) {
                    clip = AudioSystem.getClip();
                    clip.open(in);
                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        FloatControl gain = (FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
                        gain.setValue(name.endsWith("_loop") ? -14f : name.startsWith("music/") ? -9f : -4f);
                    }
                }
            } catch (Exception ex) {
                if (clip != null) clip.close();
                clip = null;
                System.err.println("Cannot play " + path + " - " + ex);
            }
            clips.put(name, clip);
            return clip;
        }

        void effect(String name) {
            worker.execute(() -> {
                if (windowsHost) {
                    playWindows("sfx/" + name, false);
                    return;
                }
                Clip c = open("sfx/" + name);
                if (c == null) return;
                c.stop();
                c.setFramePosition(0);
                c.start();
            });
        }

        void loop(int channel, String name) {
            String previous = loops[channel];
            boolean same = java.util.Objects.equals(previous, name);
            if (same && !paused) return;
            loops[channel] = name;
            worker.execute(() -> {
                if (windowsHost) {
                    if (previous != null) windowsCommand("stop " + alias(previous));
                    if (name != null) playWindows(name, true);
                    return;
                }
                Clip old = clips.get(previous);
                if (old != null) old.stop();
                if (name == null) return;
                Clip c = open(name);
                if (c == null) return;
                if (!same) c.setFramePosition(0);
                c.loop(Clip.LOOP_CONTINUOUSLY);
            });
        }
    }

    void updateAudio() {
        if (mode == Mode.PAUSE) {
            if (!audio.paused) audio.worker.execute(() -> {
                for (String name : audio.opened) audio.windowsCommand("stop " + audio.alias(name));
                for (Clip c : audio.clips.values()) if (c != null) c.stop();
            });
            audio.paused = true;
            return;
        }
        String track = (mode == Mode.TITLE || mode == Mode.WON) ? "music/midnight_on_the_mountain"
            : mode == Mode.LOST ? "music/no_escape_from_the_mountain"
            : foes.stream().anyMatch(Entity::boss) ? "music/the_devourer_awakens"
            : scroll >= 5000 ? "music/corrupted_christmas" : "music/carol_of_the_frozen_shadows";
        audio.loop(0, track);
        audio.loop(1, mode == Mode.RUN && !campaignArena && clearTicks==0 ? "sfx/ski_glide_loop" : null);
        audio.loop(2, mode == Mode.RUN && lives == 1 ? "sfx/heartbeat_loop" : null);
        audio.paused = false;
    }

    // Reduce large source drawings once and keep native pixel art sharp.
    void load(String name, String path) throws IOException {
        art.put(name, readSprite(path));
    }

    static BufferedImage readSprite(String path) throws IOException {
        String file = "images/" + path + ".png";
        File local = new File(file);
        if (!local.exists()) local = new File("final_project", file);
        BufferedImage src = local.exists() ? ImageIO.read(local)
                : ImageIO.read(Main.class.getResource("/" + file));
        if (src.getWidth() > 160) {
            BufferedImage small = new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = small.createGraphics();
            g.drawImage(src.getScaledInstance(128,128,Image.SCALE_AREA_AVERAGING),0,0,null);
            g.dispose();
            src = small;
        }
        return src;
    }

    public Main() throws IOException {
        loadProgress();
        for (String n : monsters) load(n,n);
        for (String n : hazards) load(n,"assets/"+n);
        for (String n : scenery) load(n,"assets/"+n);
        load("deadwood","Corrupted Snow-Capped Deadwood Sprite");
        load("skier","skier");
        load("ramp","ramp");
        setPreferredSize(new Dimension(W,H));
        setBackground(INK);
        setFocusable(true);
        reset();
        updateAudio();
        audio.effect("winter_wind");
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                if (k >= keys.length || keys[k]) return;
                keys[k] = true;
                if(arena!=null) {
                    if(k==KeyEvent.VK_ESCAPE) {
                        arena.close();
                        arena=null;
                        aiming=false;
                    } else if(k==KeyEvent.VK_ENTER) arena.start();
                    return;
                }
                if (mode == Mode.TITLE && (shop || adStart!=0)) {
                    if(k==KeyEvent.VK_ESCAPE) menu();
                } else if(k==KeyEvent.VK_M && (mode==Mode.PAUSE || mode==Mode.LOST || mode==Mode.WON)) {
                    menu();
                } else if (k == KeyEvent.VK_SPACE && (mode == Mode.TITLE || mode == Mode.LOST || mode == Mode.WON)) {
                    startRun();
                } else if (k == KeyEvent.VK_P || k == KeyEvent.VK_ESCAPE) {
                    if (mode == Mode.RUN) mode = Mode.PAUSE;
                    else if (mode == Mode.PAUSE) mode = Mode.RUN;
                }
            }
            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() < keys.length) keys[e.getKeyCode()] = false;
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if(arena!=null) {
                    mouseDragged(e);
                    double scale=viewScale();
                    if(arena.view.started) aiming=SwingUtilities.isLeftMouseButton(e);
                    else if(scale>0 && Arena.START.contains((mouseX-getWidth()/2.0)/scale+360,
                            (mouseY-getHeight()/2.0)/scale+380)) arena.start();
                    return;
                }
                if(mode!=Mode.RUN) {
                    double scale=viewScale();
                    if(scale>0 && SwingUtilities.isLeftMouseButton(e))
                        menuClick((e.getX()-getWidth()/2.0)/scale+W/2.0,
                                  (e.getY()-getHeight()/2.0)/scale+H/2.0);
                    return;
                }
                aiming = true;
                mouseDragged(e);
                if(aiming && cooldown==0) throwBall();
            }
            public void mouseDragged(MouseEvent e) { mouseX=e.getX(); mouseY=e.getY(); }
            public void mouseReleased(MouseEvent e) { aiming=false; }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            public void focusLost(FocusEvent e) {
                java.util.Arrays.fill(keys,false);
                aiming=false;
                if (mode == Mode.RUN) mode=Mode.PAUSE;
            }
        });
    }

    void reset() {
        course.clear(); foes.clear(); balls.clear(); flakes.clear(); trail.clear();
        lastDirection=0; cameraX=0; drift=0; lives=maxHealth(); volleys=0;
        ticks=scroll=kills=shield=boost=cooldown=warning=weaponTime=0;
        weapon=null;
        stormClock=0; nextStorm=FIRST_WHITEOUT_METER;
        campaignStage=clearTicks=clearBonus=0; campaignArena=false; arenaPlayerX=360; enemyBolts.clear();
        nextBoss=500;
        nextRow=200;
        row(555,1); row(755,2);
        spawn(0); spawn(3);
    }
    String pick(String[] names) { return names[random.nextInt(names.length)]; }

    void row(int y, int number) {
        // Cover the farthest sideways travel possible before the row scrolls away.
        for(int block=-5;block<=5;block++) {
            int lane=random.nextInt(5), hazardKind=random.nextBoolean()?2:4;
            for(int i=0;i<5;i++) {
                int x=block*W+72+i*144+random.nextInt(45)-22;
                int kind=(i+5-lane)%5;
                if(block==0 && kind==3 && number%6==0)
                    course.add(new Entity(number%12==6?LANCE:FROST,x,y));
                else if(kind==0) {
                    if(number%6==0) course.add(new Entity("gift",x,y));
                    else if(number%2==0) course.add(new Entity("ramp",x,y));
                } else if(kind==1) {
                    course.add(new Entity("coin",x,y));
                } else if(kind==hazardKind) {
                    course.add(new Entity(random.nextInt(8)==0 ? "deadwood":pick(hazards),x,y));
                } else if(kind!=3 && random.nextBoolean()) {
                    course.add(new Entity("coin",x,y));
                }
            }
        }
    }

    // Keep the skier centered and move everything else in screen coordinates.
    void pan(double dx) {
        cameraX+=dx;
        for(Entity o:course) o.x-=dx;
        for(Entity f:foes) f.x-=dx;
        for(Entity b:balls) b.x-=dx;
        for(Entity p:flakes) p.x-=dx;
        for(Entity p:trail) p.x-=dx;
    }
    void spawn(int type) {
        boolean boss=type==8;
        int edge=random.nextInt(4);
        Entity f=new Entity(monsters[type], edge==0 ? -40 : edge==1 ? W+40 : 70+random.nextInt(580),
            edge<2 ? 110+random.nextInt(470) : edge==2 ? -40 : H+40);
        if(boss) { f.x=W/2; f.y=0; warning=105; }
        f.hp=boss ? 12+3*campaignStage : (type>=6 ? 3 : type==0 || type==3 ? 1 : 2)+campaignStage/3;
        foes.add(f);
        if (boss) audio.effect("boss_appearance");
        else if (type==5) audio.effect("wendigo_screech");
    }

    void burst(double x,double y,Color color) {
        for(int i=0;i<14;i++) {
            Entity p=new Entity(color==RED ? "red":color==GOLD ? "gold":"snow",x,y);
            p.vx=random.nextDouble()*8-4;
            p.vy=random.nextDouble()*8-4;
            flakes.add(p);
        }
    }

    // Keep gameplay in the original coordinate system at every window size.
    double viewScale() {
        return Math.min(getWidth()/(double)W, getHeight()/(double)H);
    }

    void throwBall() {
        double scale = viewScale();
        if (scale <= 0) return;
        double dx = (mouseX - getWidth()/2.0)/scale + W/2.0 - playerX();
        double dy = (mouseY - getHeight()/2.0)/scale + H/2.0 - Y;
        String kind=weapon!=null?weapon:starter;
        boolean scatter=SCATTER.equals(starter);
        int triple=tripleSpread(rank(Upgrade.TRIPLE),volleys++);
        int spread=scatter?1+triple:triple;
        double speed=(scatter?19:14)+(LANCE.equals(kind)?10:0)+2*rank(Upgrade.VELOCITY);
        for(int i=-spread;i<=spread;i++) {
            double angle=Math.atan2(dy,dx)+i*(scatter?.30:.24);
            Entity b=new Entity(kind,playerX(),Y);
            b.scatter=scatter;
            if(LANCE.equals(kind)) b.pierced=new java.util.HashSet<>();
            b.vx=speed*Math.cos(angle);
            b.vy=speed*Math.sin(angle);
            balls.add(b);
        }
        cooldown=Math.max(1,scatter?
            (boost>0?10-rank(Upgrade.FIRE)/2:20-rank(Upgrade.FIRE)):
            (boost>0?5-rank(Upgrade.FIRE)/2:11-rank(Upgrade.FIRE)));
    }

    void hurt(String sound) { hurt(sound,1); }
    void hurt(String sound,int amount) {
        if(shield>0 || boost>0) return;
        burst(playerX(),Y,RED);
        lives=Math.max(0,lives-amount);
        audio.effect(lives==0 ? "game_over" : sound);
        shield=85+30*rank(Upgrade.GUARD);
        if(lives==0) { mode=Mode.LOST; aiming=false; saveProgress(); }
    }

    boolean canHit(Entity f,Entity b) {
        return f.hp>0 && f.y>48 && f.x>0 && f.x<W && f.y<H && f.distance(b.x,b.y)<(f.boss()?46:26);
    }
    void damageSolo(Entity target,int damage) {
        if(target.hp<=0) return;
        target.hit=6;
        target.hp=Math.max(0,target.hp-damage);
        if(target.hp==0) {
            kills++;
            coins+=killReward(target.boss());
            saveProgress();
            audio.effect(target.boss() ? "checkpoint" : "ice_crack");
        }
    }
    void frostBurst(Entity b,int damage) {
        b.age=100;
        for(Entity f:foes) {
            if(f.hp<=0 || f.distance(b.x,b.y)>95) continue;
            f.frozen=120;
            damageSolo(f,damage+1);
        }
        burst(b.x,b.y,ICE_BLUE);
    }
    void stepSoloShots() {
        if(cooldown==0 && aiming) throwBall();
        for(Entity b:balls) {
            b.x+=b.vx; b.y+=b.vy;
            int damage=(1+rank(Upgrade.POWER))*(doubleDamage?2:1);
            if(LANCE.equals(b.name)) {
                for(Entity f:foes) {
                    if(!canHit(f,b) || !b.pierced.add(f)) continue;
                    damageSolo(f,damage+1);
                    burst(f.x,f.y,MINT);
                    if(b.pierced.size()==3) { b.age=100; break; }
                }
                continue;
            }
            if(FROST.equals(b.name)) {
                if(b.age>=(b.scatter?SCATTER_LIFETIME-1:24) || foes.stream().anyMatch(f->canHit(f,b))) frostBurst(b,damage);
                continue;
            }
            for(Entity f:foes) {
                if(!canHit(f,b)) continue;
                int radius=20*rank(Upgrade.BLAST);
                for(Entity target:foes) {
                    if(target.hp<=0 || (target!=f && target.distance(f.x,f.y)>=radius)) continue;
                    damageSolo(target,target==f ? damage : Math.max(1,damage/2));
                }
                burst(b.x,b.y,f.hp==0 ? RED:Color.WHITE);
                b.age=100;
                break;
            }
        }
        balls.removeIf(b->++b.age>((b.scatter||SCATTER.equals(b.name))?SCATTER_LIFETIME:65));
    }
    void beginCampaign() {
        int i=campaignStage,n=bossCount(i);
        course.clear(); foes.clear(); balls.clear(); trail.clear(); flakes.clear(); enemyBolts.clear();
        boost=warning=stormClock=0; nextStorm=stageGate(i)+1;
        campaignArena=true; arenaPlayerX=360; drift=0; arenaPeriod=Math.max(124,180-i*5); arenaDamage=2+i/4;
        for(int j=0;j<n;j++) {
            int k=(i+j)%BOSS_NAMES.length; double anchor=W*(j+1.0)/(n+1);
            Entity f=new Entity(monsters[BOSS_TYPES[k]],anchor,BOSS_Y);
            f.elite=true; f.bossName=BOSS_NAMES[k]; f.anchor=anchor; f.hp=f.maxHp=140+45*i;
            f.attack=(i+j)%3; f.clock=-45-j*24; f.lock=360;
            foes.add(f);
        }
        audio.effect("boss_appearance"); saveProgress();
    }
    double[] strikeLanes(Entity f) {
        return java.util.stream.DoubleStream.of(f.lock,f.lock-130,f.lock+130)
            .filter(lane->lane>=38 && lane<=682).toArray();
    }
    void clearCampaign() {
        clearBonus=stageBonus(campaignStage++);
        campaignArena=false; enemyBolts.clear(); balls.clear(); foes.clear(); flakes.clear(); course.clear();
        clearTicks=150; coins+=clearBonus; lives=Math.min(maxHealth(),lives+2); shield=120; drift=0;
        nextRow=scroll+200; nextBoss=scroll/10+500;
        if(campaignStage==STAGE_COUNT) { mode=Mode.WON; aiming=false; }
        saveProgress(); audio.effect("checkpoint");
    }
    void stepCampaign() {
        ticks++;
        if(shield>0) shield--;
        if(cooldown>0) cooldown--;
        if(weaponTime>0 && --weaponTime==0) weapon=null;
        int direction=(keys[39]||keys['D']?1:0)-(keys[37]||keys['A']?1:0);
        drift=.68*drift+2.6*(1+.12*rank(Upgrade.SPEED))*direction;
        arenaPlayerX=Math.max(38,Math.min(682,arenaPlayerX+drift));
        for(Entity p:flakes) { p.x+=p.vx; p.y+=p.vy; p.vy+=.16; }
        flakes.removeIf(p->++p.age>17);
        stepSoloShots();
        foes.removeIf(f->f.hp<=0);
        if(foes.isEmpty()) { clearCampaign(); return; }
        for(Entity f:foes) {
            f.age++; if(f.hit>0) f.hit--; if(f.frozen>0) f.frozen--;
            int t=++f.clock;
            if(t==1) f.lock=arenaPlayerX;
            if(f.attack==1 && t>=45 && t<85) {
                double p=t<60?(t-45)/15.0:t<68?1:1-(t-68)/17.0;
                f.x=f.anchor+(Math.max(55,Math.min(665,f.lock))-f.anchor)*p;
                f.y=BOSS_Y+(Y-BOSS_Y)*p;
                if(t>=53 && t<=73 && f.distance(arenaPlayerX,Y)<43) hurt("player_hit",arenaDamage+1);
            } else { f.x=f.anchor; f.y=BOSS_Y; }
            if(f.attack==0 && t==45) {
                double angle=Math.atan2(Y-f.y,f.lock-f.x),speed=(4.5+campaignStage*.35)*(1-.035*rank(Upgrade.SLOW));
                int spread=2+campaignStage/5;
                for(int j=-spread;j<=spread;j++) {
                    double theta=angle+j*.21;
                    Entity b=new Entity("enemyBolt",f.x,f.y); b.vx=Math.cos(theta)*speed; b.vy=Math.sin(theta)*speed;
                    enemyBolts.add(b);
                }
            }
            if(f.attack==2 && t==50) for(double lane:strikeLanes(f)) {
                burst(lane,Y,ICE_BLUE);
                if(Math.abs(arenaPlayerX-lane)<38) hurt("player_hit",arenaDamage);
            }
            if(t>=arenaPeriod) { f.clock=0; f.attack=(f.attack+1)%3; }
            if(mode==Mode.LOST) return;
        }
        for(Entity b:enemyBolts) {
            b.x+=b.vx; b.y+=b.vy;
            if(b.distance(arenaPlayerX,Y)<23) { hurt("player_hit",arenaDamage); b.y=800; }
        }
        enemyBolts.removeIf(b->b.x<=0||b.x>=W||b.y<=95||b.y>=H);
    }
    void step() {
        if(arena!=null) { arena.step(); return; }
        if(adStart!=0 && System.nanoTime()-adStart>=AD_DURATION) {
            adStart=0;
            rewardReady=true;
            audio.effect("checkpoint");
        }
        if(mode!=Mode.RUN) return;
        if(clearTicks>0) {
            if(--clearTicks==0) { row(555,1); row(755,2); spawn(0); spawn(3); }
            return;
        }
        if(campaignArena) { stepCampaign(); return; }
        ticks++;
        int level=Math.min(8,scroll/3000)+Math.min(4,campaignStage/2);
        int speed=4+level/3+(boost>0 ? 4 : 0);
        if(campaignStage<STAGE_COUNT && scroll+speed>=stageGate(campaignStage)*10) {
            scroll=stageGate(campaignStage)*10; best=Math.max(best,scroll/10); beginCampaign(); return;
        }
        scroll+=speed;
        stepWeather();
        best=Math.max(best,scroll/10);
        if(shield>0) shield--;
        if(boost>0) boost--;
        if(warning>0) warning--;
        if(weaponTime>0 && --weaponTime==0) weapon=null;
        if(cooldown>0) cooldown--;
        int direction=(keys[39] || keys['D'] ? 1:0)-(keys[37] || keys['A'] ? 1:0);
        drift=drift*.68+direction*2.1*(1+.12*rank(Upgrade.SPEED));
        if(direction!=0 && direction!=lastDirection) audio.effect("ski_swish");
        lastDirection=direction;
        pan(drift);
        for(Entity p:trail) p.y-=speed;
        trail.removeIf(p->p.y<40);
        trail.add(new Entity("",player,Y-16));
        if(scroll>=nextRow) {
            row(H+40,nextRow/200+2);
            nextRow+=200;
        }
        for(Entity o:course) {
            o.y-=speed;
            if(o.name.equals("coin")) {
                if(o.distance(player,Y)<coinRadius(rank(Upgrade.MAGNET))) {
                    coins++;
                    saveProgress();
                    audio.effect("pickup");
                    burst(o.x,o.y,GOLD);
                    o.y=-100;
                }
                continue;
            }
            if(Math.abs(player-o.x)<28 && Math.abs(Y-o.y)<24) {
                if(isWeapon(o.name)) {
                    weapon=o.name; weaponTime=600;
                    audio.effect("checkpoint");
                } else if(o.name.equals("gift")) {
                    audio.effect(lives<maxHealth() ? "pickup" : "cursed_pickup");
                    lives=Math.min(maxHealth(),lives+1); shield=110;
                } else if(o.name.equals("ramp")) {
                    boost=95;
                    audio.effect("speed_boost");
                } else hurt("crash");
                burst(o.x,o.y,Color.WHITE);
                o.y=-100;
                if(mode==Mode.LOST) return;
            }
        }
        course.removeIf(o->o.y<0);
        if(scroll/10>=nextBoss) { spawn(8); nextBoss+=500; }
        foes.removeIf(f -> !f.boss() && Math.abs(f.x-player)>W);
        if(foes.isEmpty() || (ticks%enemyInterval(level)==0 && foes.size()<enemyLimit(level)))
            spawn(random.nextInt(Math.min(8,4+level)));
        stepSoloShots();
        foes.removeIf(f->f.hp<=0);
        for(Entity f:foes) {
            double slow=1-.06*rank(Upgrade.SLOW);
            double d=Math.max(1,f.distance(player,Y));
            int phase=++f.age%115;
            if(f.boss() && Math.abs(f.x-player)>W/2) f.x+=Math.copySign(6,player-f.x);
            double chill=f.frozen>0?.45:1;
            if(f.frozen>0) f.frozen--;
            if(f.hit>0) f.hit--;
            else if(phase<78) {
                double pace=((f.boss()?1.35:2.05)+level*.14)*slow*chill;
                f.x+=(player-f.x)*pace/d;
                f.y+=(Y-f.y)*pace/d;
            } else if(phase==78) {
                f.vx=(player-f.x)*8*slow/d; f.vy=(Y-f.y)*8*slow/d;
            } else if(phase>=98) {
                f.x+=f.vx*chill; f.y+=f.vy*chill;
            }
            if(f.distance(player,Y)<(f.boss()?45:27)) {
                hurt("player_hit");
                if(mode==Mode.LOST) return;
                if(boost>0 && !f.boss()) damageSolo(f,f.hp);
                f.y+=f.y<Y ? -130:130;
                f.age=0;
            }
        }
        foes.removeIf(f->f.hp<=0);
        for(Entity p:flakes) { p.x+=p.vx; p.y+=p.vy; p.vy+=.16; }
        flakes.removeIf(p->++p.age>17);
    }

    void sprite(Graphics2D g,String name,double x,double y,int size) {
        g.drawImage(art.get(name),(int)x-size/2,(int)y-size/2,size,size,null);
    }
    void label(Graphics2D g,String text,int x,int y,int size,Color color) {
        g.setFont(new Font(Font.MONOSPACED,Font.BOLD,size));
        g.setColor(color);
        g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);
    }
    void lights(Graphics2D g,int y) {
        for(int i=0;i<36;i++) {
            int x=i*20, h=y+(int)(9*Math.sin(i*.53));
            g.setColor(INK); g.fillRect(x,h,21,3);
            g.setColor(i%3==0 ? GOLD:i%3==1 ? MINT:new Color(255,66,87));
            g.fillRoundRect(x+7,h+2,7,10,6,6);
        }
    }
    void slope(Graphics2D g) {
        g.setPaint(new GradientPaint(0,0,new Color(53,55,63),0,H,new Color(184,185,189)));
        g.fillRect(0,0,W,H);
        int groundX=(int)Math.round(cameraX);
        // Small windblown drifts and debris travel with the snow.
        for(int i=0;i<240;i++) {
            int x=Math.floorMod(i*317-groundX,W+100)-50;
            int y=Math.floorMod(i*113-scroll,H+100)-50;
            if(i<12) {
                sprite(g,scenery[(i*7)%scenery.length],x,y,42);
            } else {
                g.setColor(i%3==0 ? new Color(20,20,24,50):new Color(255,255,255,85));
                g.fillRect(x,y,3+i%14,2);
                if(i%7==0) g.fillRect(x+6,y-3,19,3);
            }
        }
        g.setColor(new Color(245,245,245,155));
        for(Entity p:trail) for(int offset:new int[]{-9,9}) g.fillRect((int)p.x+offset,(int)p.y,3,10);
        for(Entity o:course) {
            int x=(int)o.x,y=(int)o.y;
            if(isWeapon(o.name)) {
                g.setColor(INK); g.fillOval(x-20,y-20,40,40);
                g.setColor(weaponColor(o.name)); g.setStroke(new BasicStroke(3));
                g.drawOval(x-17,y-17,34,34);
                label(g,LANCE.equals(o.name)?"L":"F",x,y+6,17,weaponColor(o.name));
            } else if(o.name.equals("coin")) {
                g.setColor(INK); g.fillOval(x-14,y-14,28,28);
                g.setColor(GOLD); g.fillOval(x-12,y-12,24,24);
                g.setColor(new Color(184,104,14)); g.drawOval(x-9,y-9,18,18);
                g.fillRect(x-2,y-6,4,12);
            } else if(o.name.equals("gift")) {
                g.setColor(INK); g.fillRect(x-19,y-17,38,36);
                g.setColor(RED); g.fillRect(x-16,y-14,32,30);
                g.setColor(GOLD); g.fillRect(x-3,y-14,6,30); g.fillRect(x-16,y-5,32,6);
                g.drawOval(x-12,y-24,12,10); g.drawOval(x,y-24,12,10);
            } else {
                g.setColor(o.name.equals("ramp") ? MINT:RED);
                g.fillOval(x-26,y+15,52,11);
                sprite(g,o.name,x,y,o.name.equals("ramp")?46:64);
            }
        }
    }
    void button(Graphics2D g,Rectangle rect,String text,Color background,Color ink) {
        g.setColor(background);
        g.fillRoundRect(rect.x,rect.y,rect.width,rect.height,14,14);
        label(g,text,rect.x+rect.width/2,rect.y+rect.height/2+6,17,ink);
    }

    void starterButton(Graphics2D g,Rectangle r,String name,String detail,String id,Color accent) {
        boolean selected=id.equals(starter);
        g.setColor(selected?MINT:new Color(28,51,75)); g.fillRoundRect(r.x,r.y,r.width,r.height,14,14);
        if(!selected) {
            g.setColor(INK); g.fillRoundRect(r.x+2,r.y+2,r.width-4,r.height-4,12,12);
        }
        label(g,(selected?"*  ":"")+name,r.x+r.width/2,r.y+18,16,selected?INK:accent);
        label(g,detail,r.x+r.width/2,r.y+35,13,selected?INK:new Color(179,202,220));
    }
    void drawMenu(Graphics2D g) {
        if(!shop && adStart==0) {
            button(g,USERS,"Leaderboard / "+username,MINT,INK);
            label(g,"COINS  "+coins,525,74,21,GOLD);
        } else label(g,"COINS  "+coins,360,74,21,GOLD);
        if(adStart!=0) {
            double progress=Math.min(1,(System.nanoTime()-adStart)/(double)AD_DURATION);
            label(g,"SIMULATED AD",360,144,23,MINT);
            sprite(g,"skier",360+(int)(95*Math.sin(progress*30)),254,120);
            label(g,"DOUBLE DAMAGE",360,384,45,GOLD);
            label(g,"Finish to unlock for your next run",360,426,18,Color.WHITE);
            g.setColor(INK); g.fillRect(100,483,520,16);
            g.setColor(MINT); g.fillRect(100,483,(int)(520*progress),16);
            label(g,(int)Math.ceil(30*(1-progress))+" seconds left",360,551,22,Color.WHITE);
            button(g,BACK,"Cancel without reward",RED,Color.WHITE);
        } else if(shop) {
            label(g,shopPage==0?"SOLO UPGRADES   1/2":"SOLO UPGRADES   2/2",360,129,31,Color.WHITE);
            for(Upgrade u:Upgrade.values()) {
                if(u.ordinal()/5!=shopPage) continue;
                Rectangle buy=buyButton(u);
                int y=buy.y;
                g.setColor(INK); g.fillRoundRect(60,y-10,600,74,15,15);
                label(g,u.title+"   "+rank(u)+"/"+MAX_LEVEL,257,y+18,21,Color.WHITE);
                String effect=u.effect;
                if(u==Upgrade.TRIPLE) {
                    int next=Math.min(MAX_LEVEL,rank(u)+1);
                    if(next<=5) {
                        int interval=6-next;
                        effect=(SCATTER.equals(starter)?"Extra 2 shards every ":"3-way volley every ")+(interval==1?"shot":interval+" shots");
                    } else {
                        int interval=11-next;
                        effect="+2 shards each shot; +2 every "+(interval==1?"shot":interval+" shots");
                    }
                }
                label(g,effect,257,y+46,16,MINT);
                boolean max=rank(u)>=MAX_LEVEL;
                button(g,buy,max?"MAX":price(u)+" coins",max?MINT:coins>=price(u)?GOLD:Color.GRAY,INK);
            }
            button(g,SHOP_BACK,"BACK  /  ESC",MINT,INK);
            button(g,PAGE,shopPage==0?"HEALTH + WEAPONS >":"< CORE UPGRADES",GOLD,INK);
        } else {
            sprite(g,"mountain_devourer",360,178,180);
            sprite(g,"demon-deer",210,213,98);
            sprite(g,monsters[2],510,213,108);
            label(g,"BLACK ICE",364,329,81,RED);
            label(g,"BLACK ICE",360,324,81,Color.WHITE);
            label(g,"A   C O R R U P T E D   C H R I S T M A S",360,359,17,GOLD);
            label(g,"A / D or arrows to carve    P to pause",360,407,17,Color.WHITE);
            label(g,"Aim with the mouse and hold to throw",360,436,17,Color.WHITE);
            label(g,"STARTING WEAPON  /  SELECT FOR SOLO",360,459,14,GOLD);
            starterButton(g,START_SNOW,"SNOWBALL","Balanced range",SNOW,Color.WHITE);
            starterButton(g,START_SCATTER,"ICE SCATTERGUN","3 short-range shards",SCATTER,SCATTER_BLUE);
            button(g,MULTI,"MULTIPLAYER   /   HOST OR JOIN",Color.WHITE,INK);
            button(g,PLAY,"SPACE  /  SOLO",RED,Color.WHITE);
            button(g,STORE,"UPGRADE SHOP",GOLD,INK);
            button(g,AD,rewardReady?"READY  /  2x damage next run":"Watch simulated ad (30s)  /  2x damage next run",MINT,INK);
        }
    }

    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();
        double scale = viewScale();
        g.translate((getWidth()-W*scale)/2, (getHeight()-H*scale)/2);
        g.scale(scale, scale);
        g.clipRect(0, 0, W, H);
        if(arena!=null) {
            arena.draw(g);
            g.dispose();
            return;
        }
        if(campaignArena) {
            g.setPaint(new GradientPaint(0,0,new Color(16,27,53),0,H,new Color(86,115,136)));
            g.fillRect(0,0,W,H);
            g.setColor(new Color(144,182,211,51));
            for(int i=0;i<8;i++) { g.fillRect(0,120+i*85,W,1); g.fillRect(i*96,95,1,H-95); }
            g.setColor(new Color(119,211,237,102)); g.fillRect(0,95,12,H-95); g.fillRect(708,95,12,H-95);
            for(Entity f:foes) {
                int t=f.clock;
                if(t<1||t>65) continue;
                if(f.attack==1) {
                    g.setColor(new Color(255,66,99,t<45?73:140)); g.fillRect((int)f.lock-31,110,62,Y-70);
                }
                if(f.attack==2) for(double lane:strikeLanes(f)) {
                    g.setColor(t<50?new Color(255,182,92,85):new Color(198,243,255,153));
                    g.fillOval((int)lane-38,Y-23,76,46);g.setColor(GOLD);g.setStroke(new BasicStroke(2));g.drawOval((int)lane-38,Y-23,76,46);
                }
                if(f.attack==0&&t<45) {
                    g.setColor(new Color(135,223,255,153));g.setStroke(new BasicStroke(2));g.drawLine((int)f.x,(int)f.y,(int)f.lock,Y);
                }
            }
            for(Entity b:enemyBolts) {
                g.setColor(RED);g.fillOval((int)b.x-11,(int)b.y-11,22,22);
                g.setColor(ICE_BLUE);g.fillOval((int)b.x-7,(int)b.y-7,14,14);
            }
        } else slope(g);
        for(Entity f:foes) {
            int x=(int)f.x,y=(int)f.y;
            int size=f.boss()?106:64;
            if(!f.elite && f.age%115>=78 && f.age%115<98) {
                g.setColor(RED); g.setStroke(new BasicStroke(3));
                g.drawLine(x,y,x+(int)(17*f.vx),y+(int)(17*f.vy));
                label(g,"!",x,y-size/2,24,RED);
            }
            g.setColor(new Color(46,16,46,75)); g.fillOval(x-24,y+19,48,11);
            sprite(g,f.name,x+(f.hit%2)*4,y+(int)(3*Math.sin(f.age*.3)),size);
            if(f.frozen>0) {
                g.setColor(ICE_BLUE); g.setStroke(new BasicStroke(2));
                g.drawOval(x-size/2,y-size/2,size,size);
            }
            if(f.elite) {
                g.setColor(INK);g.fillRoundRect(x-49,y+size/2,98,9,5,5);
                g.setColor(RED);g.fillRoundRect(x-47,y+size/2+2,94*f.hp/f.maxHp,5,3,3);
                label(g,f.bossName,x,y-60,12,GOLD);
                if(f.clock>0&&f.clock<66) label(g,ATTACKS[f.attack],x,y+size/2+22,12,f.attack==0?ICE_BLUE:GOLD);
            } else if(f.hp>1 || f.boss()) {
                g.setColor(RED);
                for(int i=0;i<f.hp;i++) g.fillRect(x-f.hp*3+i*6,y+size/2,5,5);
            }
        }
        int x=(int)playerX();
        if(boost>0 || shield>0) {
            g.setColor(boost>0 ? MINT:GOLD); g.setStroke(new BasicStroke(3));
            g.drawOval(x-31,Y-31,62,62);
        }
        g.rotate(drift*.034,x,Y);
        g.drawImage(art.get("skier"),x-16,Y-23,32,46,null);
        g.rotate(-drift*.034,x,Y);
        for(Entity b:balls) {
            if(SCATTER.equals(b.name)||b.scatter) {
                Graphics2D shard=(Graphics2D)g.create();
                shard.translate(b.x,b.y); shard.rotate(Math.atan2(b.vy,b.vx));
                if(FROST.equals(b.name)) shard.scale(1.55,1.55);else if(LANCE.equals(b.name)) shard.scale(1.35,.85);
                Polygon crystal=new Polygon(new int[]{11,-6,-10,-6},new int[]{0,-5,0,5},4);
                shard.setColor(FROST.equals(b.name)?ICE_BLUE:LANCE.equals(b.name)?MINT:SCATTER_BLUE); shard.fillPolygon(crystal);
                shard.setColor(INK); shard.setStroke(new BasicStroke(1.5f)); shard.drawPolygon(crystal);
                shard.setColor(Color.WHITE); shard.fillRect(-5,-1,12,2);
                shard.dispose();
            } else if(LANCE.equals(b.name)) {
                Graphics2D bolt=(Graphics2D)g.create();
                bolt.translate(b.x,b.y); bolt.rotate(Math.atan2(b.vy,b.vx));
                bolt.setColor(MINT); bolt.fillRoundRect(-13,-3,24,6,5,5);
                bolt.dispose();
            } else {
                int size=FROST.equals(b.name)?15:8, bx=(int)b.x,by=(int)b.y;
                g.setColor(INK); g.fillOval(bx-size,by-size,size*2,size*2);
                g.setColor(FROST.equals(b.name)?ICE_BLUE:Color.WHITE);
                g.fillOval(bx-size+2,by-size+2,size*2-4,size*2-4);
            }
        }
        for(Entity p:flakes) {
            g.setColor(p.name.equals("red")?RED:p.name.equals("gold")?GOLD:Color.WHITE);
            g.fillRect((int)p.x,(int)p.y,5,5);
        }
        double storm=stormStrength();
        if(storm>0) {
            g.setPaint(new RadialGradientPaint(player,Y,215,new float[]{70f/215f,1f},
                new Color[]{new Color(9,16,31,0),new Color(9,16,31,(int)(storm*232))}));
            g.fillRect(0,0,W,H);
        }
        int snowCount=campaignArena?28:snowDensity(scroll/10)+(int)(180*storm);
        int wind=ticks/3+(int)(90*storm);
        Color thickSnow=new Color(227,239,255,208);
        for(int i=0;i<snowCount;i++) {
            g.setColor(i<95?Color.WHITE:thickSnow);
            int size=2+i%3+(i>=95?(int)(storm*2):0);
            g.fillRect(Math.floorMod(i*173+wind,W),Math.floorMod(i*121-ticks*(2+i%4),H),size,size);
        }
        if(lives==1) {
            g.setPaint(new GradientPaint(0,H,new Color(170,0,32,150),0,H-150,new Color(170,0,32,0)));
            g.fillRect(0,H-150,W,150);
        }
        if(mode==Mode.TITLE) {
            g.setColor(new Color(6,11,29,214)); g.fillRect(0,0,W,H);
            lights(g,24);
            drawMenu(g);
            if(saveFailed) label(g,"Could not save progress",360,708,15,Color.PINK);
            lights(g,718);
        } else {
            g.setColor(INK); g.fillRect(0,0,W,53);
            label(g,"LIFE "+lives+"/"+maxHealth(),78,34,19,lives==1?Color.PINK:GOLD);
            label(g,scroll/10+" m",252,34,21,Color.WHITE);
            label(g,"KILLS "+kills,423,34,18,MINT);
            label(g,"BEST "+best+" m",612,34,17,Color.WHITE);
            g.setColor(INK); g.fillRoundRect(12,60,158,32,10,10);
            label(g,"COINS "+coins,91,82,16,GOLD);
            g.setColor(INK); g.fillRoundRect(234,60,252,32,10,10);
            if(weapon!=null)
                label(g,(SCATTER.equals(starter)?"SCATTER":"SNOWBALL")+" + "+(LANCE.equals(weapon)?"PIERCE":"FROST")+" "+((weaponTime+59)/60)+"s",360,82,15,weaponColor(weapon));
            else label(g,SCATTER.equals(starter)?"ICE SCATTERGUN":"SNOWBALL",360,82,16,SCATTER.equals(starter)?SCATTER_BLUE:Color.WHITE);
            if(doubleDamage) {
                g.setColor(INK); g.fillRoundRect(550,60,158,32,10,10);
                label(g,"2x DAMAGE",629,82,16,MINT);
            }
            if(campaignArena) {
                g.setColor(INK);g.fillRoundRect(150,98,420,34,10,10);
                label(g,"BOSS ARENA "+(campaignStage+1)+" / "+STAGE_COUNT+"  •  "+foes.size()+" REMAIN",360,121,18,GOLD);
            } else if(stormClock>0) {
                g.setColor(INK); g.fillRoundRect(218,98,284,34,10,10);
                label(g,stormClock>STORM_LENGTH?"WHITEOUT IN "+((stormClock-STORM_LENGTH+59)/60)+"s":"WHITEOUT",
                    360,121,18,stormClock>STORM_LENGTH?GOLD:ICE_BLUE);
            }
            if(!campaignArena&&clearTicks==0&&mode!=Mode.WON) {
                g.setColor(INK);g.fillRoundRect(170,660,380,34,10,10);
                label(g,"STAGE "+(campaignStage+1)+"/"+STAGE_COUNT+"  •  BOSS AT "+stageGate(campaignStage)+" m",360,682,16,GOLD);
            }
            if(warning>0 || boost>0 || shield>0) {
                g.setColor(INK); g.fillRect(177,704,366,38);
                label(g,warning>0?"THE DEVOURER HAS AWOKEN":boost>0?"RAPID FIRE  /  INVINCIBLE":"SHIELDED",
                    360,730,19,warning>0?Color.PINK:MINT);
            }
            if(clearTicks>0&&mode!=Mode.WON) {
                g.setColor(new Color(8,12,29,238));g.fillRoundRect(65,240,590,245,10,10);
                label(g,"STAGE "+campaignStage+" CLEARED!",360,310,42,MINT);
                label(g,"+"+clearBonus+" COINS   /   UP TO +2 LIFE",360,360,22,GOLD);
                label(g,"Next boss at "+stageGate(campaignStage)+" meters",360,407,20,Color.WHITE);
            }
            if(mode!=Mode.RUN) {
                boolean lost=mode==Mode.LOST,won=mode==Mode.WON;
                g.setColor(new Color(8,12,29,222)); g.fillRect(0,210,W,340);
                lights(g,216);
                label(g,won?"MOUNTAIN CONQUERED":lost?"SILENT NIGHT":"PAUSED",360,327,won?36:50,Color.WHITE);
                label(g,scroll/10+" m    /    "+kills+" kills",360,382,22,GOLD);
                if(won) label(g,"11/11 STAGES  •  +"+clearBonus+" COINS",360,410,19,MINT);
                button(g,MENU,"M  /  MAIN MENU",GOLD,INK);
                label(g,lost||won?"SPACE to retry":"P to resume",360,449,22,MINT);
            }
        }
        g.dispose();
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            try {
                JFrame frame=new JFrame("Black Ice | A Corrupted Christmas");
                Main game=new Main();
                frame.addWindowListener(new WindowAdapter() {
                    public void windowClosing(WindowEvent e) {
                        if(game.arena!=null) game.arena.close();
                        if(game.mode==Mode.RUN || game.mode==Mode.PAUSE || game.saveFailed)
                            game.saveProgress();
                    }
                });
                frame.setContentPane(game);
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.pack();
                frame.setResizable(true);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
                game.requestFocusInWindow();
                new Timer(17,e->{game.step(); game.updateAudio(); game.repaint();}).start();
            } catch(IOException e) { throw new UncheckedIOException(e); }
        });
    }
}
