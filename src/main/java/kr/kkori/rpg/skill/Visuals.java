package kr.kkori.rpg.skill;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** 스킬에 쓰는 입체 이펙트. 빛기둥, 벼락, 내리꽂히는 무기, 튀어 오르는 땅을 바닐라 엔티티로 띄우고 거둔다. */
public final class Visuals {

    private static final int DEBRIS_TICKS = 18;
    private static final int DEBRIS_STEP = 3;
    private static final double GRAVITY = 0.06;
    private static final Display.Brightness BRIGHT = new Display.Brightness(15, 15);
    /** 아이콘의 무기는 오른쪽 위를 향하므로 이만큼 돌리면 아래를 향한다 */
    private static final float POINT_DOWN = (float) Math.toRadians(-135);

    private final Plugin plugin;
    private final Set<Display> shown = new HashSet<>();

    public Visuals(Plugin plugin) {
        this.plugin = plugin;
    }

    <T extends Display> T spawn(Location at, Class<T> type, Consumer<T> setup) {
        T display = at.getWorld().spawn(at, type, spawned -> {
            spawned.setPersistent(false);
            setup.accept(spawned);
        });
        shown.add(display);
        return display;
    }

    void remove(Display display) {
        shown.remove(display);
        display.remove();
    }

    void later(int ticks, Runnable action) {
        plugin.getServer().getScheduler().runTaskLater(plugin, action, ticks);
    }

    public void removeAll() {
        shown.forEach(Display::remove);
        shown.clear();
    }

    // 빛과 벼락

    /** 하늘에서 내리꽂히는 빛기둥. 겹겹의 빛이 확 펼쳐졌다가 가늘어지며 사라진다. */
    void light(Location ground, double height, double width, int hold, Palette color) {
        float lean = (float) Math.toRadians(Fx.random(-9, 9));
        ray(ground, height, width, lean, 0, hold, 0x50000000 | color.main());
        ray(ground, height, width * 0.62, lean, 1, hold, 0x78000000 | color.core());
        ray(ground, height, width * 0.3, lean, 2, hold, 0xD8FFFFFF);
    }

    /** 글자 없는 글상자의 배경을 늘려 만든 빛 한 겹. 어느 쪽에서 보아도 정면으로 보인다. */
    private void ray(Location ground, double height, double width, float lean, int layer, int hold, int color) {
        TextDisplay ray = spawn(level(ground), TextDisplay.class, display -> {
            display.text(Component.text(" "));
            display.setBackgroundColor(Color.fromARGB(color));
            display.setBillboard(Display.Billboard.VERTICAL);
            display.setBrightness(BRIGHT);
            display.setViewRange(3);
            display.setTransformation(ray(height, width * 0.1, lean, layer));
        });
        later(2, () -> move(ray, 2, ray(height, width, lean, layer)));
        later(4 + hold, () -> move(ray, 6, ray(height, 0.01, lean, layer)));
        later(10 + hold, () -> remove(ray));
    }

    private static Transformation ray(double height, double width, float lean, int layer) {
        // 빈칸 하나의 배경은 가로 1/8, 세로 1/4블록이고 오른쪽으로 1/80블록 치우쳐 있다
        Vector3f size = new Vector3f((float) width * 8, (float) height * 4, 1);
        Quaternionf rotation = new Quaternionf().rotateZ(lean);
        Vector3f place = rotation.transform(new Vector3f(-size.x / 80, -0.4f, layer * 0.06f));
        return new Transformation(place, rotation, size, new Quaternionf());
    }

    /**
     * 다치게 하지 않는 벼락
     *
     * @param loud 천둥소리를 낼지. 여러 번 칠 때는 하나만 낸다.
     */
    void lightning(Location ground, boolean loud) {
        // 땅속 블록이 아니라 그 위의 허공을 치게 해 구리의 녹이 벗겨지지 않게 한다
        LightningStrike strike = ground.getWorld().strikeLightningEffect(ground.clone().add(0, 0.05, 0));
        strike.setSilent(!loud);
    }

    // 무기

    /** 거대한 무기가 하늘에서 떨어져 땅에 꽂힌다. */
    void plunge(ItemStack weapon, Location ground, double size, double height, int fall, int stay) {
        Quaternionf rotation = new Quaternionf().rotateZ(POINT_DOWN + (float) Fx.random(-0.2, 0.2));
        Vector3f scale = new Vector3f((float) size);
        ItemDisplay item = item(weapon, ground, Display.Billboard.VERTICAL,
                new Transformation(new Vector3f(0, (float) height, 0), rotation, scale, new Quaternionf()));
        Vector3f planted = new Vector3f(0, (float) size * 0.5f, 0);
        later(2, () -> move(item, fall, new Transformation(planted, rotation, scale, new Quaternionf())));
        later(2 + fall + stay, () -> move(item, 4,
                new Transformation(new Vector3f(), rotation, new Vector3f(0.01f), new Quaternionf())));
        later(6 + fall + stay, () -> remove(item));
    }

    private ItemDisplay item(ItemStack item, Location at, Display.Billboard billboard, Transformation transformation) {
        return spawn(level(at), ItemDisplay.class, display -> {
            display.setItemStack(item);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBillboard(billboard);
            display.setBrightness(BRIGHT);
            display.setViewRange(2);
            display.setTransformation(transformation);
        });
    }

    /** 날을 바깥으로 하고 주위를 도는 무기들 */
    final class Halo {

        private static final int STEP = 2;

        private final List<ItemDisplay> blades = new ArrayList<>();
        private final float size;

        Halo(ItemStack weapon, Location center, int count, double size) {
            this.size = (float) size;
            for (int i = 0; i < count; i++) {
                blades.add(item(weapon, center, Display.Billboard.FIXED, place(0, 0.1, 0.05)));
            }
        }

        private Transformation place(double angle, double radius, double scale) {
            Vector3f at = new Vector3f((float) (Math.cos(angle) * radius), 0, (float) (Math.sin(angle) * radius));
            Quaternionf rotation = new Quaternionf().rotateY((float) -angle).rotateX((float) Math.toRadians(65))
                    .rotateZ((float) Math.toRadians(-45));
            return new Transformation(at, rotation, new Vector3f((float) (size * scale)), new Quaternionf());
        }

        /** 2틱마다 부른다. */
        void turn(Location center, double angle, double radius) {
            for (int i = 0; i < blades.size(); i++) {
                ItemDisplay blade = blades.get(i);
                blade.setTeleportDuration(STEP);
                blade.teleport(level(center));
                move(blade, STEP, place(angle + Math.TAU * i / blades.size(), radius, 1));
            }
        }

        void end() {
            blades.forEach(Visuals.this::remove);
            blades.clear();
        }
    }

    /** 용의 머리. 바닐라 드래곤 머리를 크게 띄운다. */
    final class DragonHead {

        private final BlockDisplay head;
        private final float size;

        DragonHead(Location at, Vector direction, double size, Color glow) {
            this.size = (float) size;
            this.head = spawn(level(at), BlockDisplay.class, display -> {
                display.setBlock(Material.DRAGON_HEAD.createBlockData());
                display.setBrightness(BRIGHT);
                display.setViewRange(2);
                display.setGlowing(true);
                display.setGlowColorOverride(glow);
                display.setTeleportDuration(2);
                display.setTransformation(facing(direction));
            });
        }

        /** 머리 블록은 북쪽(-z)을 본다. */
        private Transformation facing(Vector direction) {
            Vector ahead = direction.clone().normalize();
            Quaternionf rotation = new Quaternionf().rotateY((float) Math.atan2(-ahead.getX(), -ahead.getZ()))
                    .rotateX((float) Math.asin(Math.clamp(ahead.getY(), -1, 1)));
            Vector3f corner = rotation.transform(new Vector3f(-0.5f, -0.25f, -0.5f).mul(size));
            return new Transformation(corner, rotation, new Vector3f(size), new Quaternionf());
        }

        void moveTo(Location at, Vector direction) {
            if (head.isValid()) {
                head.teleport(level(at));
                move(head, 2, facing(direction));
            }
        }

        void end() {
            remove(head);
        }
    }

    /** 불타는 바위. 블록을 여러 각도로 겹쳐 울퉁불퉁한 덩어리로 만든다. */
    final class Boulder {

        private final List<BlockDisplay> parts = new ArrayList<>();

        Boulder(Location at, double size) {
            Material[] rocks = {Material.MAGMA_BLOCK, Material.BLACKSTONE, Material.MAGMA_BLOCK, Material.NETHERRACK, Material.MAGMA_BLOCK};
            for (Material rock : rocks) {
                float width = (float) (size * Fx.random(0.65, 0.85));
                Quaternionf rotation = new Quaternionf().rotateXYZ((float) Fx.random(0, 3), (float) Fx.random(0, 3), (float) Fx.random(0, 3));
                Vector3f corner = rotation.transform(new Vector3f(-width / 2));
                parts.add(spawn(level(at), BlockDisplay.class, display -> {
                    display.setBlock(rock.createBlockData());
                    display.setBrightness(BRIGHT);
                    display.setViewRange(3);
                    display.setTeleportDuration(1);
                    display.setTransformation(new Transformation(corner, rotation, new Vector3f(width), new Quaternionf()));
                }));
            }
        }

        void moveTo(Location at) {
            parts.forEach(part -> part.teleport(level(at)));
        }

        void end() {
            parts.forEach(Visuals.this::remove);
            parts.clear();
        }
    }

    // 블록 조각

    /** at 아래 drop칸 안의 땅. 없으면 null */
    static Location floor(Location at, double drop) {
        RayTraceResult hit = at.getWorld().rayTraceBlocks(at, new Vector(0, -1, 0), drop, FluidCollisionMode.NEVER, true);
        return hit == null ? null : hit.getHitPosition().toLocation(at.getWorld());
    }

    /** 발밑 땅의 블록 */
    static BlockData ground(Location at) {
        Material type = at.clone().subtract(0, 0.5, 0).getBlock().getType();
        return (type.isSolid() && type.isBlock() ? type : Material.STONE).createBlockData();
    }

    /** 땅의 조각이 튀어 올랐다 떨어진다. */
    void debris(Location center, int count, double radius, double power) {
        BlockData block = ground(center);
        for (int i = 0; i < count; i++) {
            double angle = Fx.random(0, Math.TAU);
            double away = Fx.random(radius * 0.4, radius); // 한가운데에 선 사람의 눈앞으로 솟지 않게 한다
            Location at = center.clone().add(Math.cos(angle) * away, 0.1, Math.sin(angle) * away);
            Vector speed = new Vector(Math.cos(angle) * Fx.random(0.04, 0.2), Fx.random(0.3, 0.6), Math.sin(angle) * Fx.random(0.04, 0.2))
                    .multiply(power);
            fling(at, block, speed, (float) Fx.random(0.2, 0.55));
        }
    }

    private void fling(Location at, BlockData block, Vector speed, float size) {
        Vector3f axis = new Vector3f((float) Fx.random(-1, 1), (float) Fx.random(-1, 1), (float) Fx.random(-1, 1.1)).normalize();
        double turn = Fx.random(0.12, 0.3);
        BlockDisplay piece = spawn(level(at), BlockDisplay.class, display -> {
            display.setBlock(block);
            display.setTransformation(piece(speed, axis, turn, size, 0));
        });
        for (int time = 0; time < DEBRIS_TICKS; time += DEBRIS_STEP) {
            int next = time + DEBRIS_STEP;
            later(2 + time, () -> move(piece, DEBRIS_STEP, piece(speed, axis, turn, size, next)));
        }
        later(2 + DEBRIS_TICKS, () -> remove(piece));
    }

    private static Transformation piece(Vector speed, Vector3f axis, double turn, float size, int time) {
        Vector3f place = speed.clone().multiply(time).toVector3f();
        place.y -= (float) (GRAVITY * time * time / 2);
        float scale = size * (time > DEBRIS_TICKS - 6 ? Math.max(0.05f, (DEBRIS_TICKS - time) / 6f) : 1);
        Quaternionf rotation = new Quaternionf().rotateAxis((float) (turn * time), axis);
        return block(place, rotation, new Vector3f(scale, scale, scale));
    }

    /**
     * 땅에서 기둥이 솟았다 가라앉는다.
     *
     * @param lean 기둥 끝이 기우는 방향과 정도
     */
    void spike(Location ground, BlockData block, double width, double height, Vector lean, int delay, int hold) {
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), lean.clone().setY(1).toVector3f().normalize())
                .rotateY((float) Fx.random(0, Math.TAU));
        Vector3f size = new Vector3f((float) width, (float) height, (float) width);
        Transformation hidden = block(new Vector3f(0, (float) -height - 0.4f, 0), rotation, size);
        later(delay + 1, () -> {
            BlockDisplay spike = spawn(level(ground), BlockDisplay.class, display -> {
                display.setBlock(block);
                display.setTransformation(hidden);
            });
            later(2, () -> move(spike, 3, block(new Vector3f(0, -0.15f, 0), rotation, size)));
            later(5 + hold, () -> move(spike, 8, hidden));
            later(13 + hold, () -> remove(spike));
        });
    }

    /** 블록의 밑면 가운데가 place에 오게 한다. */
    private static Transformation block(Vector3f place, Quaternionf rotation, Vector3f size) {
        Vector3f corner = rotation.transform(new Vector3f(-size.x / 2, 0, -size.z / 2));
        return new Transformation(corner.add(place), rotation, size, new Quaternionf());
    }

    private static void move(Display display, int ticks, Transformation transformation) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(transformation);
    }

    private static Location level(Location at) {
        return new Location(at.getWorld(), at.getX(), at.getY(), at.getZ());
    }
}
