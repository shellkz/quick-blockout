package quick.blockout.exporter;

/**
 * Direction the camera looks at the model from, in degrees.
 *
 * <p>{@code yaw} turns around the Y axis: 0 puts the camera on +z looking toward -z
 * (the model's front), and it grows counter-clockwise seen from above, so 90 is on +x.
 * {@code pitch} is the elevation: 0 looks level, positive looks down from above,
 * 90 looks straight down.
 */
public record ViewAngle(double yaw, double pitch) {

    public ViewAngle {
        if (!Double.isFinite(yaw) || !Double.isFinite(pitch)) {
            throw new IllegalArgumentException("angles must be finite");
        }
        if (pitch < -90 || pitch > 90) {
            throw new IllegalArgumentException("pitch must be between -90 and 90 degrees: " + pitch);
        }
    }

    /** File name stem such as {@code yaw090_pitch045}. */
    public String fileName() {
        return "yaw" + format(yaw) + "_pitch" + format(pitch);
    }

    private static String format(double degrees) {
        if (degrees == Math.rint(degrees)) {
            long whole = (long) degrees;
            return (whole < 0 ? "-" : "") + String.format("%03d", Math.abs(whole));
        }
        return String.valueOf(degrees).replace('.', 'p');
    }
}
