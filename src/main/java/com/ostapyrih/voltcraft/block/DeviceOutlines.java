package com.ostapyrih.voltcraft.block;

/**
 * Outlines of converters and switchgear, in pixels of the model that looks north. Every one reaches the edge of its
 * block only with the strips that carry the screws, two to six pixels above the ground.
 */
public final class DeviceOutlines {
    /** Front of an inverter with its sockets, and of a bridge to FE. */
    public static final double INVERTER_FRONT = 5.0;
    public static final double BRIDGE_FRONT = 4.0;
    public static final double SOCKET_HEIGHT = 4.4;
    public static final double CHARGER_BACK = 12.5;

    private static final double[] FRONT_STRIP = {3, 2, 0, 13, 6, 4};
    private static final double[] BACK_STRIP = {3, 2, 11, 13, 6, 16};

    public static final TurnedShape INVERTER = new TurnedShape(new double[]{2.5, 0, INVERTER_FRONT, 13.5, 12.8, 12.6}, BACK_STRIP,
        new double[]{13.5, 2, 3, 16, 6, 13});
    public static final TurnedShape CONTROLLER = new TurnedShape(new double[]{3.5, 0, 4, 12.5, 11.6, 11}, FRONT_STRIP, BACK_STRIP);
    public static final TurnedShape BRICK = new TurnedShape(new double[]{2, 0, 2, 14, 6.4, 14}, FRONT_STRIP, BACK_STRIP);
    public static final TurnedShape HEAT_SINK = new TurnedShape(new double[]{1.5, 0, 2.5, 14.5, 8, 13.5}, FRONT_STRIP, new double[]{0.5, 2, 13, 15.5, 6, 16});
    public static final TurnedShape TRANSFORMER = new TurnedShape(new double[]{1.6, 0, 4, 14.4, 12.4, 12}, FRONT_STRIP, BACK_STRIP);
    public static final TurnedShape CHARGER = new TurnedShape(new double[]{2.5, 0, 3.5, 13.5, 8, CHARGER_BACK}, FRONT_STRIP, new double[]{4, 8, 9.6, 12, 10.2, 10.8});
    public static final TurnedShape CANS = new TurnedShape(new double[]{1, 0, 2, 15, 11.8, 14}, new double[]{5.5, 2, 0, 10.5, 6, 16});
    public static final TurnedShape FE_BRIDGE = new TurnedShape(new double[]{2, 0, BRIDGE_FRONT, 14, 10.6, 13}, new double[]{3, 10.6, 6, 13, 14.6, 11},
        new double[]{0, 5, 4.5, 16, 10.6, 11.5}, BACK_STRIP);
    public static final TurnedShape EU_BRIDGE = new TurnedShape(new double[]{2, 0, BRIDGE_FRONT, 14, 10.6, 13}, new double[]{5, 10.6, 5.5, 11, 14.6, 11.5},
        new double[]{5.5, 2, 0, 10.5, 6, 4}, new double[]{14, 2, 5.5, 16, 6, 10.5}, BACK_STRIP);

    /** Half the width of a breaker, and of one that also watches the leakage. */
    public static final double BREAKER_HALF = 2.4;
    public static final double RESIDUAL_HALF = 4.2;
    public static final TurnedShape BREAKER = breaker(BREAKER_HALF);
    public static final TurnedShape RESIDUAL_BREAKER = breaker(RESIDUAL_HALF);
    public static final TurnedShape FUSE = new TurnedShape(new double[]{4.5, 0, 2, 11.5, 3.4, 14}, new double[]{6.2, 3.4, 2.8, 9.8, 7, 13.2},
        new double[]{7, 1.6, 0, 9, 3.4, 16});
    public static final TurnedShape KNIFE_CLOSED = new TurnedShape(new double[]{0, 0, 0, 16, 1.2, 16}, new double[]{6.2, 1.2, 0.6, 9.8, 5.4, 14.2});
    public static final TurnedShape KNIFE_OPEN = new TurnedShape(new double[]{0, 0, 0, 16, 1.2, 16}, new double[]{6.2, 1.2, 2.6, 9.8, 5.4, 14.2},
        new double[]{7, 5.4, 3.4, 9, 13.4, 12});
    public static final TurnedShape CONTACTOR = new TurnedShape(new double[]{3, 0, 3, 13, 10.4, 13}, new double[]{6, 10.4, 6, 10, 11.8, 10},
        new double[]{7, 2.6, 0, 9, 4.6, 16}, new double[]{0, 2.6, 7, 16, 4.6, 9});
    public static final TurnedShape BUSBAR = new TurnedShape(new double[]{0, 0, 0, 16, 1, 16}, new double[]{6.8, 1, 2.6, 9.2, 7, 13.4}, new double[]{5.5, 7, 0, 10.5, 9.6, 16});

    private DeviceOutlines() {
    }

    private static TurnedShape breaker(double half) {
        return new TurnedShape(new double[]{8 - half, 0, 2.5, 8 + half, 5.2, 13.5}, new double[]{8 - half, 5.2, 5, 8 + half, 7.4, 11},
            new double[]{7, 2.6, 0, 9, 5, 16});
    }

    /** Middle of a socket in a row of {@code count}, across the front. */
    public static double socketAcross(int socket, int count) {
        return 8.0 + 3.4 * ((count - 1) / 2.0 - socket);
    }
}
