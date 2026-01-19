package mikeshafter.doorz;

import com.bergerkiller.bukkit.common.utils.BlockUtil;
import com.bergerkiller.bukkit.common.utils.LogicUtil;
import com.bergerkiller.bukkit.common.utils.ParseUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.GlassPane;
import org.bukkit.entity.EntityType;
import java.util.*;


public class DoorzUtil {

public static Map<Location, PlatformGate> gates = Collections.synchronizedMap(new HashMap<>());

/**
 * Parse a string to ticks
 *
 * @param timestring String containing the time to parse
 * @return Number of ticks
 */
public static long parseTicks(String timestring) {
    long rval = 0;
    if (!LogicUtil.nullOrEmpty(timestring)) {
        String[] parts = timestring.split(":");
        if (parts.length == 1) {
            //Seconds display only
            rval = (long) (ParseUtil.parseDouble(parts[0], 0.0)*20);
        } else if (parts.length == 2) {
            //Min:Sec
            rval = ParseUtil.parseLong(parts[0], 0)*1200;
            rval += ParseUtil.parseLong(parts[1], 0)*20;
        } else if (parts.length == 3) {
            //Hour:Min:Sec
            rval = ParseUtil.parseLong(parts[0], 0)*72000;
            rval += ParseUtil.parseLong(parts[1], 0)*1200;
            rval += ParseUtil.parseLong(parts[2], 0)*20;
        }
    }
    return rval;
}

/**
 * Opens a door given its location and direction
 *
 * @param loc {@link org.bukkit.Location} of the door
 * @param direction direction to open the door in
 * @param openTime time the door should stay open
 * @param radius If there are no {@link org.bukkit.entity.Player} within this radius, the door will stay closed.
*/
public static void openDoor (Location loc, BlockFace direction, long openTime, int radius) {
    Block block = loc.getBlock();
    // optimise code
    if (!(block.getType() == Material.AIR || block.getType() == Material.CAVE_AIR || block.getType() == Material.VOID_AIR) && (block.getBlockData() instanceof Fence || block.getBlockData() instanceof GlassPane) && !loc.getWorld().getNearbyEntities(loc, radius, radius, radius, (entity) -> entity.getType() == EntityType.PLAYER).isEmpty()) {
        PlatformGate platformGate = new PlatformGate(block, direction, openTime);
        platformGate.openGate();
        gates.put(loc, platformGate);
    }
}

/**
 * Closes a door given its location
 *
 * @param loc {@link org.bukkit.Location} of the door
*/
public static void closeDoor (Location loc) {
    if (gates.get(loc) != null) {
        //Doorz.getPlugin(Doorz.class).getLogger().info("Closing gate " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ());
        gates.get(loc).closeGate(false);
        gates.remove(loc);
    }
}

/**
 * Closes a door given its world, x, y and z coordinates.
 *
 * @param world World the door is found in
 * @param x X coordinate of the door
 * @param y Y coordinate of the door
 * @param z Z coordinate of the door
*/
public static void closeDoor(World world, int x, int y, int z) {
    Location location = new Location(world, x, y, z);
    closeDoor(location);
}

/**
 * Turn relative coordinates into absolute coordinates
 *
 * @param str Relative coordinate string
 * @param i   Current coordinate integer
 * @return Absolute coordinates from relative coordinates
 */
public static int parseRelative (String str, int i) {
    if (!str.startsWith("~")) return Integer.parseInt(str);
    if (str.substring(1).isEmpty()) return i;
    return i + Integer.parseInt(str.substring(1));
}

/**
 * Gets the block to reference when using a sign
 *
 * @param sign Sign to check
 * @return The block to reference
 */
public static Block getReferenceBlock (org.bukkit.block.Sign sign) {
    return sign.getBlockData() instanceof org.bukkit.block.data.type.WallSign ? BlockUtil.getAttachedBlock((Block) sign) : sign.getBlock();
}

/**
 * Gets the way a sign is facing
 *
 * @param sign Sign to parse
 * @return Returns the rotation of a standing sign, and the facing of a wall sign.
 */
public static BlockFace getSignFacing (org.bukkit.block.Sign sign) {
    return sign.getBlockData() instanceof org.bukkit.block.data.type.WallSign w ? w.getFacing() : sign.getBlockData() instanceof org.bukkit.block.data.type.Sign s ? s.getRotation() : BlockFace.SELF;
}

/**
 * Converts a list of Components componentList to a list of Strings.
 *
 * @param cList The component to parse.
 * @return a list of Strings from the list of Components
 */
public static List<String> parseComponents (List<Component> cList) {
    List<String> r = new ArrayList<>(); cList.forEach(c -> r.add(parseComponent(c))); return r;
}

/**
 * Converts a Component c to a String. For the other way around, use {@link TextComponent#content(String)}.
 *
 * @param c The component to parse.
 * @return the Component in String format
 */
public static String parseComponent (final Component c) {
    return c instanceof TextComponent ? ((TextComponent) c).content() : c == null ? "" : c.examinableName();
}
}
