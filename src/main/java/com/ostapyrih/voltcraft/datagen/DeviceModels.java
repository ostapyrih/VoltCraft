package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.ConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.FeInverterBlock;
import com.ostapyrih.voltcraft.block.conversion.InverterBlock;
import com.ostapyrih.voltcraft.block.conversion.RectifierBlock;
import com.ostapyrih.voltcraft.block.conversion.ThreePhaseRectifierBlock;
import com.ostapyrih.voltcraft.block.conversion.TransformerBlock;
import com.ostapyrih.voltcraft.block.generation.ChargeControllerBlock;
import com.ostapyrih.voltcraft.block.storage.CapacitorBankBlock;
import com.ostapyrih.voltcraft.block.storage.MainsChargerBlock;
import com.ostapyrih.voltcraft.simulation.conversion.ConverterType;
import com.ostapyrih.voltcraft.simulation.conversion.TransformerType;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;

import static com.ostapyrih.voltcraft.datagen.VoltcraftModelGenerator.solid;

/** Models of converters and switchgear, built from plain boxes. The outlines are in {@link DeviceOutlines}. */
final class DeviceModels {
    private final VoltcraftModelGenerator generator;

    DeviceModels(VoltcraftModelGenerator generator) {
        this.generator = generator;
    }

    boolean has(Block block) {
        return block instanceof AbstractPowerConverterBlock || block instanceof EuConverterBlock || block instanceof ThreePhaseRectifierBlock
            || block instanceof MainsChargerBlock || block instanceof FeInverterBlock || block instanceof CapacitorBankBlock;
    }

    ModelFile model(String name, Block block) {
        return switch (block) {
            case InverterBlock inverter -> inverter(name, inverter.getInverterType().getOutlets());
            case ChargeControllerBlock controller -> controller(name);
            case TransformerBlock transformer -> transformer(name, transformer.getTransformerType() == TransformerType.STEP_DOWN);
            case ConverterBlock converter when converter.getConverterType() == ConverterType.LINEAR_LDO -> heatSink(name, 0);
            case ConverterBlock converter -> brick(name);
            case RectifierBlock rectifier -> heatSink(name, name.endsWith("bridge") ? 4 : -4);
            case ThreePhaseRectifierBlock rectifier -> heatSink(name, 6);
            case MainsChargerBlock charger -> mainsCharger(name);
            case CapacitorBankBlock bank -> capacitorBank(name);
            case FeInverterBlock bridge -> feBridge(name);
            default -> euBridge(name);
        };
    }

    private BlockModelBuilder start(String name, String body) {
        BlockModelBuilder model = generator.models().withExistingParent(name, generator.mcLoc("block/block"));
        texture(model, "particle", body);
        texture(model, "body", body);
        texture(model, "dark", "generator_dark");
        texture(model, "steel", "battery_steel");
        return model;
    }

    private void texture(BlockModelBuilder model, String key, String picture) {
        model.texture(key, generator.modLoc("block/" + picture));
    }

    /** Strip out to the edge of the block; its end shows the screws of the side's picture where they are on a full block. */
    private void strip(BlockModelBuilder model, String picture, Direction side, double from, double to, double depth) {
        String key = "strip_" + side.getName();
        texture(model, key, picture);
        double[] b = switch (side) {
            case NORTH -> new double[]{from, 0, to, depth};
            case SOUTH -> new double[]{from, 16 - depth, to, 16};
            case EAST -> new double[]{16 - depth, from, 16, to};
            default -> new double[]{0, from, depth, to};
        };
        model.element().from((float) b[0], 2.0F, (float) b[1]).to((float) b[2], 6.0F, (float) b[3])
            .allFaces((face, look) -> look.texture(face == side ? "#" + key : "#dark")).end();
    }

    /** A part of a picture on the front ({@code z}) of a case. */
    private void crop(BlockModelBuilder model, String picture, float[] uv, double x, double y, double z, double halfWidth) {
        texture(model, "label", picture);
        double halfHeight = halfWidth * (uv[3] - uv[1]) / (uv[2] - uv[0]);
        model.element().from((float) (x - halfWidth), (float) (y - halfHeight), (float) z - 0.05F).to((float) (x + halfWidth), (float) (y + halfHeight), (float) z)
            .face(Direction.NORTH).uvs(uv[0], uv[1], uv[2], uv[3]).texture("#label").end().end();
    }

    /** The same on a lid, to be read from the front. */
    private void cropOnLid(BlockModelBuilder model, String picture, float[] uv, double y, double z, double halfWidth) {
        texture(model, "label", picture);
        double half = halfWidth * (uv[3] - uv[1]) / (uv[2] - uv[0]);
        model.element().from((float) (8.0 - halfWidth), (float) y, (float) (z - half)).to((float) (8.0 + halfWidth), (float) y + 0.05F, (float) (z + half))
            .face(Direction.UP).uvs(uv[2], uv[3], uv[0], uv[1]).texture("#label").end().end();
    }

    /** An upright can of eight sides. */
    private static void can(BlockModelBuilder model, String texture, double x, double z, double radius, double low, double high) {
        double half = radius * Math.tan(Math.PI / 8.0);
        for (int turn = 0; turn < 2; turn++) {
            for (int across = 0; across < 2; across++) {
                double dx = across == 0 ? radius : half;
                double dz = across == 0 ? half : radius;
                var element = model.element().from((float) (x - dx), (float) low, (float) (z - dz)).to((float) (x + dx), (float) high - 0.01F * (2 * turn + across), (float) (z + dz));
                if (turn == 1) {
                    element.rotation().origin((float) x, 8.0F, (float) z).axis(Direction.Axis.Y).angle(45.0F).end();
                }
                element.allFaces((side, face) -> face.texture("#" + texture)).end();
            }
        }
    }

    private static final float[] DISPLAY = {2, 1, 14, 9};
    private static final float[] WAVE = {2, 9, 14, 13};

    /** Upright case with cooling fins behind; the game draws the blades of the fan. */
    private ModelFile inverter(String name, int outlets) {
        BlockModelBuilder model = start(name, name + "_case");
        double front = DeviceOutlines.INVERTER_FRONT;
        solid(model, "body", 2.5, 1, front, 13.5, 12.4, 11);
        solid(model, "dark", 2.8, 12.4, front + 0.3, 13.2, 12.8, 10.7);
        for (double x : new double[]{3.2, 11.2}) {
            solid(model, "dark", x, 0, front + 0.5, x + 1.6, 1, 11);
        }
        for (int i = 0; i < 8; i++) {
            double x = 2.8 + 1.42 * i;
            solid(model, "steel", x, 6.4, 11, x + 0.45, 12, 12.6);
        }
        strip(model, name + "_back", Direction.SOUTH, 3, 13, 5);
        strip(model, name + "_right", Direction.EAST, 3, 13, 2.5);
        solid(model, "dark", 7.9, 8.4, front - 0.2, 13.1, 11.2, front);
        crop(model, name + "_front", outlets == 0 ? new float[]{2, 2, 13, 9} : WAVE, 10.5, 9.8, front - 0.2, outlets == 0 ? 2.0 : 2.3);
        solid(model, "dark", 3.4, 8.1, front - 0.05, 6.8, 11.5, front);
        VoltcraftModelGenerator.pipe(model, "dark", 5.1, 9.8, 1.9, 0.3, front - 0.5, front);
        for (int i = 0; i < outlets; i++) {
            generator.port(model, PlugType.SCHUKO, DeviceOutlines.socketAcross(i, outlets), DeviceOutlines.SOCKET_HEIGHT, front, false);
        }
        return model;
    }

    private ModelFile controller(String name) {
        BlockModelBuilder model = start(name, name + "_case");
        solid(model, "body", 3.5, 0.6, 4, 12.5, 11.6, 9.5);
        solid(model, "dark", 4, 0, 4.5, 12, 0.6, 10.5);
        for (int i = 0; i < 7; i++) {
            double x = 3.7 + 1.36 * i;
            solid(model, "steel", x, 6.4, 9.5, x + 0.45, 11.2, 11);
        }
        solid(model, "dark", 4.4, 6.4, 3.8, 11.6, 11.2, 4);
        crop(model, name + "_front", DISPLAY, 8, 8.8, 3.8, 3.3);
        strip(model, name + "_front", Direction.NORTH, 3, 13, 4);
        strip(model, name + "_back", Direction.SOUTH, 3, 13, 6.5);
        return model;
    }

    /** A flat finned case on a mounting plate. */
    private ModelFile brick(String name) {
        BlockModelBuilder model = start(name, name + "_case");
        solid(model, "steel", 2, 0, 2, 14, 0.6, 14);
        solid(model, "body", 3, 0.6, 3, 13, 5.2, 13);
        for (double x : new double[]{3.0, 4.0, 11.4, 12.4}) {
            solid(model, "body", x, 5.2, 3, x + 0.6, 6.4, 13);
        }
        cropOnLid(model, name + "_front", DISPLAY, 5.2, 8, 3.0);
        strip(model, name + "_front", Direction.NORTH, 3, 13, 3);
        strip(model, name + "_back", Direction.SOUTH, 3, 13, 3);
        return model;
    }

    /** @param parts diodes on the sink; negative for flat transistors; 0 for one regulator */
    private ModelFile heatSink(String name, int parts) {
        BlockModelBuilder model = start(name, name + "_case");
        texture(model, "lead", "battery_post");
        solid(model, "steel", 1.5, 0, 2.5, 14.5, 1.6, 13.5);
        for (int i = 0; i < 4; i++) {
            solid(model, "steel", 1.5 + 0.95 * i, 1.6, 2.5, 2.0 + 0.95 * i, 8, 13.5);
            solid(model, "steel", 14.0 - 0.95 * i, 1.6, 2.5, 14.5 - 0.95 * i, 8, 13.5);
        }
        solid(model, "body", 5.2, 1.6, 2.6, 10.8, 2.2, 13.4);
        if (parts == 0) {
            solid(model, "dark", 5.8, 2.2, 4.5, 10.2, 5.4, 11.5);
            cropOnLid(model, name + "_front", DISPLAY, 5.4, 8, 2.0);
        }
        int rows = Math.abs(parts) / 2;
        for (int i = 0; i < Math.abs(parts); i++) {
            double x = i % 2 == 0 ? 6.6 : 9.4;
            double z = 8.0 + (rows == 2 ? 4.0 : 3.0) * (i / 2 - (rows - 1) / 2.0);
            if (parts > 0) {
                solid(model, "steel", x - 1.1, 2.2, z - 1.1, x + 1.1, 3.4, z + 1.1);
                solid(model, "dark", x - 0.8, 3.4, z - 0.8, x + 0.8, 5.4, z + 0.8);
                solid(model, "lead", x - 0.25, 5.4, z - 0.25, x + 0.25, 7.2, z + 0.25);
            } else {
                solid(model, "dark", x - 1.1, 2.2, z - 1.4, x + 1.1, 3.2, z + 1.4);
                solid(model, "lead", x - 0.8, 2.2, z + 1.4, x + 0.8, 2.6, z + 1.9);
            }
        }
        if (parts > 0) {
            // Straps that join the pigtails of each row of diodes.
            for (double x : new double[]{6.6, 9.4}) {
                solid(model, "lead", x - 0.35, 7.2, 3.6, x + 0.35, 7.5, 12.4);
            }
        }
        strip(model, name + "_front", Direction.NORTH, 3, 13, 2.5);
        strip(model, name + "_back", Direction.SOUTH, parts == 6 ? 0.5 : 3, parts == 6 ? 15.5 : 13, 2.5);
        return model;
    }

    /** A closed iron core with a coil on each leg; the one for the higher voltage has more turns. */
    private ModelFile transformer(String name, boolean stepDown) {
        BlockModelBuilder model = start(name, "core_iron");
        texture(model, "coil", "coil_copper");
        solid(model, "body", 2.6, 0.8, 6, 13.4, 3.2, 10);
        solid(model, "body", 2.6, 10, 6, 13.4, 12.4, 10);
        for (boolean left : new boolean[]{false, true}) {
            double x = left ? 11.9 : 4.1;
            solid(model, "body", x - 1.5, 3.2, 6, x + 1.5, 10, 10);
            double turns = left == stepDown ? 0.95 : 0.3;
            solid(model, "coil", x - 1.5 - turns, 3.8, 6 - turns - 0.6, x + 1.5 + turns, 9.4, 10 + turns + 0.6);
            for (double y : new double[]{3.3, 9.4}) {
                solid(model, "dark", x - 2.5, y, 4.3, x + 2.5, y + 0.5, 11.7);
            }
        }
        for (double z : new double[]{4.6, 10.2}) {
            solid(model, "steel", 2, 0, z, 14, 0.8, z + 1.2);
        }
        crop(model, name + "_front", DISPLAY, 8, 11.2, 6, 1.7);
        strip(model, name + "_front", Direction.NORTH, 3, 13, 4);
        strip(model, name + "_back", Direction.SOUTH, 3, 13, 4);
        return model;
    }

    private ModelFile mainsCharger(String name) {
        BlockModelBuilder model = start(name, name + "_case");
        double back = DeviceOutlines.CHARGER_BACK;
        solid(model, "body", 2.5, 0.6, 3.5, 13.5, 8, back);
        for (double x : new double[]{3.2, 11.2}) {
            solid(model, "dark", x, 0, 4, x + 1.6, 0.6, back - 0.5);
        }
        for (double x : new double[]{4, 11.2}) {
            solid(model, "dark", x, 8, 9.8, x + 0.8, 9.4, 10.6);
        }
        solid(model, "dark", 4, 9.4, 9.6, 12, 10.2, 10.8);
        for (int i = 0; i < 4; i++) {
            solid(model, "dark", 2.45, 2.4 + 1.2 * i, 5.5, 13.55, 2.9 + 1.2 * i, 11);
        }
        solid(model, "dark", 4.6, 8, 4, 11.4, 8.1, 8);
        cropOnLid(model, name + "_front", new float[]{5, 3, 13, 7}, 8.1, 6, 3.0);
        generator.picture(model, "port_inlet", 8, 4, back, 1.1, 0.9, 0.04, true);
        strip(model, name + "_front", Direction.NORTH, 3, 13, 3.5);
        return model;
    }

    private ModelFile capacitorBank(String name) {
        BlockModelBuilder model = start(name, "can_sleeve");
        texture(model, "lead", "battery_post");
        solid(model, "steel", 1, 0, 2, 15, 1.2, 14);
        for (double z : new double[]{5, 11}) {
            for (double x : new double[]{3.5, 8, 12.5}) {
                can(model, "body", x, z, 2.1, 1.2, 10.8);
                solid(model, "steel", x - 1.1, 10.8, z - 1.1, x + 1.1, 11.1, z + 1.1);
            }
            solid(model, "lead", 2.8, 11.1, z - 0.5, 13.2, 11.8, z + 0.5);
        }
        strip(model, name + "_front", Direction.NORTH, 5.5, 10.5, 2);
        strip(model, name + "_back", Direction.SOUTH, 5.5, 10.5, 2);
        return model;
    }

    private BlockModelBuilder bridgeCase(String name) {
        BlockModelBuilder model = start(name, name + "_case");
        texture(model, "core", "core_iron");
        texture(model, "coil", "coil_copper");
        solid(model, "body", 2, 0.6, DeviceOutlines.BRIDGE_FRONT, 14, 10.6, 13);
        solid(model, "dark", 2.6, 0, DeviceOutlines.BRIDGE_FRONT + 0.6, 13.4, 0.6, 12.4);
        strip(model, name + "_back", Direction.SOUTH, 3, 13, 3);
        return model;
    }

    /** A lying coil on top; ports for FE at both sides. */
    private ModelFile feBridge(String name) {
        BlockModelBuilder model = bridgeCase(name);
        solid(model, "core", 3, 10.6, 6, 4.4, 14.6, 11);
        solid(model, "core", 11.6, 10.6, 6, 13, 14.6, 11);
        solid(model, "coil", 4.4, 10.9, 6.4, 11.6, 14.3, 10.6);
        texture(model, "side_port", name + "_left");
        model.element().from(0, 5, 4.5F).to(16, 10.5F, 11.5F)
            .allFaces((side, face) -> face.texture(side.getAxis() == Direction.Axis.X ? "#side_port" : "#dark")).end();
        crop(model, name + "_front", new float[]{2, 9, 14, 13}, 8, 8.4, DeviceOutlines.BRIDGE_FRONT, 3.6);
        for (int i = 0; i < 2; i++) {
            generator.port(model, PlugType.SCHUKO, DeviceOutlines.socketAcross(i, 2), DeviceOutlines.SOCKET_HEIGHT, DeviceOutlines.BRIDGE_FRONT, false);
        }
        return model;
    }

    /** A standing coil on top; screws for energy in front and at the right. */
    private ModelFile euBridge(String name) {
        BlockModelBuilder model = bridgeCase(name);
        can(model, "core", 8, 8.5, 3, 10.6, 11.2);
        can(model, "coil", 8, 8.5, 2.6, 11.2, 13.8);
        can(model, "core", 8, 8.5, 3, 13.8, 14.6);
        crop(model, name + "_front", DISPLAY, 8, 8.2, DeviceOutlines.BRIDGE_FRONT, 2.9);
        strip(model, name + "_front", Direction.NORTH, 5.5, 10.5, 4);
        strip(model, name + "_right", Direction.EAST, 5.5, 10.5, 2);
        return model;
    }

    /** Lies on its rail with the lever up. The lever is at the far end while on, in the middle when tripped. */
    ModelFile breaker(String name, boolean residual, boolean tripped) {
        BlockModelBuilder model = start(name, "cee_grey");
        texture(model, "lead", "battery_post");
        texture(model, "flag", tripped ? "cee_red" : "generator_lamp_on");
        double half = residual ? DeviceOutlines.RESIDUAL_HALF : DeviceOutlines.BREAKER_HALF;
        solid(model, "steel", 1.5, 0, 6.6, 14.5, 0.6, 9.4);
        solid(model, "body", 8 - half, 0.6, 2.5, 8 + half, 5.2, 13.5);
        solid(model, "body", 8 - half, 5.2, 5, 8 + half, 7.4, 11);
        double x = residual ? 9.6 : 8;
        solid(model, "dark", x - 1.1, 7.4, 5.8, x + 1.1, 7.45, 10.2);
        double z = tripped ? 6.2 : 8.8;
        solid(model, "dark", x - 0.8, 7.4, z, x + 0.8, 9, z + 1.0);
        solid(model, "flag", x - 0.7, 7.38, 10.35, x + 0.7, 7.46, 10.85);
        if (residual) {
            texture(model, "test", "test_button");
            solid(model, "test", 5.2, 7.4, 7.2, 6.8, 7.8, 8.8);
        }
        for (double end : new double[]{2.6, 11.8}) {
            solid(model, "dark", 7.2, 5.15, end + 0.2, 8.8, 5.25, end + 1.4);
        }
        solid(model, "lead", 7, 2.6, 0, 9, 5, 2.5);
        solid(model, "lead", 7, 2.6, 13.5, 9, 5, 16);
        return model;
    }

    /** An open porcelain holder: two clips, and the cartridge between them. */
    ModelFile fuse(String name, boolean fitted, boolean blown) {
        BlockModelBuilder model = start(name, "porcelain");
        texture(model, "lead", "battery_post");
        solid(model, "body", 4.5, 0, 2, 11.5, 1.6, 14);
        for (boolean far : new boolean[]{false, true}) {
            double z = far ? 11.4 : 2.0;
            solid(model, "body", 5, 1.6, z, 11, 3.4, z + 2.6);
            double clip = far ? 11.8 : 3.0;
            solid(model, "lead", 6.2, 3.4, clip, 6.7, 7, clip + 1.2);
            solid(model, "lead", 9.3, 3.4, clip, 9.8, 7, clip + 1.2);
            solid(model, "lead", 7, 1.6, far ? 14 : 0, 9, 3.4, far ? 16 : 2);
        }
        if (fitted) {
            VoltcraftModelGenerator.pipe(model, "body", 8, 5.2, 0.9, 0.65, 4.4, 11.6);
            for (double z : new double[]{2.8, 11.6}) {
                solid(model, "lead", 6.7, 4.4, z, 9.3, 6, z + 1.6);
                solid(model, "lead", 7.2, 3.9, z, 8.8, 6.5, z + 1.6);
            }
            texture(model, "band", blown ? "generator_dark" : "cee_red");
            VoltcraftModelGenerator.pipe(model, "band", 8, 5.2, 1.0, 0.6, blown ? 6.2 : 7.4, blown ? 9.8 : 8.6);
        }
        return model;
    }

    /** A bare blade between two copper jaws on a slate slab, as on old switchboards. */
    ModelFile knifeSwitch(String name, boolean open) {
        BlockModelBuilder model = start(name, "slate_slab");
        texture(model, "copper", "copper_plain");
        solid(model, "body", 0, 0, 0, 16, 1.2, 16);
        solid(model, "copper", 6.2, 1.2, 0, 9.8, 1.8, 4.6);
        solid(model, "copper", 6.2, 1.2, 11.4, 9.8, 1.8, 16);
        for (double z : new double[]{2.8, 11.8}) {
            solid(model, "copper", 6.5, 1.8, z, 7.4, 5.4, z + 1.6);
            solid(model, "copper", 8.6, 1.8, z, 9.5, 5.4, z + 1.6);
        }
        solid(model, "steel", 6.2, 4.0, 12.2, 9.8, 4.6, 12.8);
        double[][] blade = {{7.45, 3.6, 2.6, 8.55, 5.0, 13.2}, {7.0, 3.4, 0.6, 9.0, 5.2, 2.6}};
        for (int i = 0; i < 2; i++) {
            double[] b = blade[i];
            var element = model.element().from((float) b[0], (float) b[1], (float) b[2]).to((float) b[3], (float) b[4], (float) b[5]);
            if (open) {
                element.rotation().origin(8, 4.3F, 12.5F).axis(Direction.Axis.X).angle(45.0F).end();
            }
            String look = i == 0 ? "#copper" : "#dark";
            element.allFaces((side, face) -> face.texture(look)).end();
        }
        return model;
    }

    /** The plunger on top goes in when the coil pulls. */
    ModelFile contactor(String name, boolean closed) {
        BlockModelBuilder model = start(name, "cee_grey");
        texture(model, "lead", "battery_post");
        texture(model, "coil", "coil_copper");
        texture(model, "lamp", closed ? "generator_lamp_on" : "generator_lamp_off");
        solid(model, "body", 3, 0, 3, 13, 3.6, 13);
        solid(model, "coil", 3.6, 3.6, 3.6, 12.4, 5.6, 12.4);
        solid(model, "body", 3, 5.6, 3, 13, 8.4, 13);
        solid(model, "dark", 4, 8.4, 4, 12, 10.4, 12);
        solid(model, "steel", 6, 10.4, 6, 10, closed ? 10.7 : 11.8, 10);
        solid(model, "lamp", 11, 8.4, 11, 12.6, 8.8, 12.6);
        for (boolean far : new boolean[]{false, true}) {
            double a = far ? 13 : 0;
            solid(model, "lead", 7, 2.6, a, 9, 4.6, a + 3);
            solid(model, "lead", a, 2.6, 7, a + 3, 4.6, 9);
        }
        return model;
    }

    /** A flat copper bar on two red insulators. */
    ModelFile busbar(String name) {
        BlockModelBuilder model = start(name, "slate_slab");
        texture(model, "copper", "copper_plain");
        texture(model, "insulator", "cee_red");
        solid(model, "body", 0, 0, 0, 16, 1, 16);
        for (double z : new double[]{3.7, 12.3}) {
            can(model, "insulator", 8, z, 1.2, 1, 7);
            can(model, "insulator", 8, z, 1.7, 3, 4.4);
        }
        solid(model, "copper", 5.5, 7, 0, 10.5, 9, 16);
        for (double z : new double[]{3.7, 8, 12.3}) {
            solid(model, "steel", 7.2, 9, z - 0.8, 8.8, 9.6, z + 0.8);
        }
        return model;
    }
}
