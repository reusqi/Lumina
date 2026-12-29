package com.lumina.client;

import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

final class LightStudio {
    static final int LIMIT = 10;
    static final String[] NAMES = {"Preset", "Portrait", "Neon", "Firelight", "Off", "Stage", "Duet"};
    final List<Lamp> lamps = new ArrayList<>();
    int selected, rig;
    Vec3 target;
    boolean dragging, colorPage, custom, atmosphere;
    boolean active = true;
    int samples = 16;
    float sun;

    static final class Lamp {
        Vec3 position;
        boolean shadows;
        float fog;
        float red, green, blue, power, reach, beam;

        Lamp(Vec3 position, StudioLook.Light source) {
            this.position = position;
            red = source.red();
            green = source.green();
            blue = source.blue();
            power = source.power();
            reach = source.radius();
            beam = source.cone();
        }

        StudioLook.Light relative(Vec3 target, float gain) {
            var offset = position.subtract(target);
            return new StudioLook.Light((float) offset.x, (float) offset.y, (float) offset.z,
                    reach, red, green, blue, power * gain, beam);
        }

        int swatch() {
            return 0xff000000 | Math.round(red * 255) << 16 | Math.round(green * 255) << 8 | Math.round(blue * 255);
        }
    }

    Lamp current() {
        return lamps.get(selected);
    }

    void place(Vec3 point) {
        custom = true;
        var lamp = current();
        lamp.position = point;
        if (lamp.power == 0) lamp.power = 1;
    }

    void reset(int index, PhotoScreen camera, Vec3 aim, StudioLook preset) {
        rig = Math.floorMod(index, NAMES.length);
        custom = false;
        selected = 0;
        target = aim;
        dragging = false;
        lamps.clear();
        var sources = switch (rig) {
            case 1 -> List.of(
                    new StudioLook.Light(-1.3f, .85f, 1.5f, 5, 1, .83f, .67f, 1.5f, 65),
                    new StudioLook.Light(1.4f, .2f, 1, 5, .5f, .75f, 1, .65f, 0),
                    new StudioLook.Light(.8f, 1, -.6f, 4, 1, .68f, .43f, 2, 0));
            case 2 -> List.of(
                    new StudioLook.Light(-1.3f, .55f, .85f, 5, .04f, .68f, 1, 1.85f, 75),
                    new StudioLook.Light(1, .25f, .4f, 5, 1, .02f, .42f, 1.8f, 0),
                    new StudioLook.Light(.5f, 1, -.5f, 4, .52f, .08f, 1, 2, 0));
            case 3 -> List.of(
                    new StudioLook.Light(-.8f, -.6f, 1.2f, 5, 1, .31f, .03f, 2.5f, 0),
                    new StudioLook.Light(1, 1, -.6f, 5, .14f, .38f, 1, 2, 0));
            case 6 -> List.of(
                    new StudioLook.Light(-3, 2.7f, -2.2f, 10, 1, .58f, .24f, 4, 38),
                    new StudioLook.Light(3, 2, -1.6f, 10, .2f, .55f, 1, 5, 37),
                    new StudioLook.Light(-1, 1.3f, 1.8f, 5, 1, .8f, .58f, 1.35f, 0));
            case 5 -> List.of(
                    new StudioLook.Light(-3, 3, 1, 10, 1, .58f, .24f, 4, 48),
                    new StudioLook.Light(3, 2, -2, 9, .2f, .55f, 1, 3, 42));
            case 4 -> List.<StudioLook.Light>of();
            default -> preset.lights();
        };
        for (var source : sources) {
            Vec3 offset = camera.worldDirection(source.x(), source.y(), source.z());
            var lamp = new Lamp(target.add(offset), source);
            if (rig == 5 || (rig == 6 && lamps.size() < 2)) {
                lamp.shadows = true;
                lamp.fog = rig == 5 ? .55f : .8f;
                active = true;
            }
            lamps.add(lamp);
        }
        while (lamps.size() < LIMIT) {
            var white = new StudioLook.Light(0, 0, 0, 5, 1, 1, 1, 0, 0);
            lamps.add(new Lamp(target.add(camera.worldDirection(0, .4, 1)), white));
        }
    }
}
