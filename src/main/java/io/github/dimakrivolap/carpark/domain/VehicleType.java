package io.github.dimakrivolap.carpark.domain;

/**
 * The vehicle sizes the car park knows about, with the API code and per-minute rate of each.
 * Adding a new size means adding one constant here.
 */
public enum VehicleType {

    SMALL(1, 10),
    MEDIUM(2, 20),
    LARGE(3, 40);

    private final int code;
    private final long pencePerMinute;

    VehicleType(int code, long pencePerMinute) {
        this.code = code;
        this.pencePerMinute = pencePerMinute;
    }

    public int code() {
        return code;
    }

    public long pencePerMinute() {
        return pencePerMinute;
    }

    /**
     * @throws InvalidVehicleTypeException if the code is not one of the known types
     */
    public static VehicleType fromCode(int code) {
        for (VehicleType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new InvalidVehicleTypeException(code);
    }
}
