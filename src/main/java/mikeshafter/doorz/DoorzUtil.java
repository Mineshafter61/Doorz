package mikeshafter.doorz;

import com.bergerkiller.bukkit.common.utils.BlockUtil;
import com.bergerkiller.bukkit.common.utils.LogicUtil;
import com.bergerkiller.bukkit.common.utils.ParseUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.GlassPane;
import java.util.*;


public class DoorzUtil {

public static Map<Location, PlatformGate> gates = Collections.synchronizedMap(new HashMap<>());
public static Set<Location> lamps = Collections.synchronizedSet(new HashSet<>());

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
 */
public static void openDoor (Location loc, BlockFace direction, long openTime) {
    Block block = loc.getBlock();

    // Only validate block type
    if (!(block.getBlockData() instanceof Fence || block.getBlockData() instanceof GlassPane) || block.getType().isAir()) return;

    // Do NOT do player detection here
    PlatformGate platformGate = new PlatformGate(block, direction, openTime);
    platformGate.openGate();

    // Use block location key (immutable)
    gates.put(block.getLocation().toBlockLocation(), platformGate);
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

public static void flashLamp (Location location, long openTicks) {
    Block block = location.getBlock();
    if (block.getState().getBlockData() instanceof Lightable lightable) {
        Runnable flashOpen = () -> {
            lightable.setLit(!lightable.isLit());
            block.setBlockData(lightable);
        };

        Runnable flashClose = () -> {
            if (!(location.getBlock().getBlockData() instanceof Fence) && !(location.getBlock().getBlockData() instanceof GlassPane)) return;
            lightable.setLit(!lightable.isLit());
            block.setBlockData(lightable);
        };

        // opening
        var open = Bukkit.getScheduler().runTaskTimer(Doorz.getPlugin(Doorz.class), flashOpen, 0, 5);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), open::cancel, 40);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), () -> {
            lightable.setLit(true);
            block.setBlockData(lightable);
            lamps.add(location);
        }, 45);

        // closing
        var close = Bukkit.getScheduler().runTaskTimer(Doorz.getPlugin(Doorz.class), flashClose, openTicks + 45, 5);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), close::cancel, openTicks + 85);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), () -> {
            lightable.setLit(false);
            block.setBlockData(lightable);
            lamps.remove(location);
        }, openTicks + 90);
    }
}

public static void flashLamp (Location location, boolean endOn) {
    Block block = location.getBlock();
    if (block.getState().getBlockData() instanceof Lightable lightable) {
        var flashTask = Bukkit.getScheduler().runTaskTimer(Doorz.getPlugin(Doorz.class), () -> {
            lightable.setLit(!lightable.isLit());
            block.setBlockData(lightable);
        }, 0, 5);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), flashTask::cancel, 40);
        Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), () -> {
            lightable.setLit(endOn);
            block.setBlockData(lightable);
            if (endOn) lamps.add(location);
            else lamps.remove(location);
        }, 45);
    }
}
   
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