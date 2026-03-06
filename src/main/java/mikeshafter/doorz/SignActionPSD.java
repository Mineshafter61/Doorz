package mikeshafter.doorz;
import com.bergerkiller.bukkit.tc.Direction;
import com.bergerkiller.bukkit.tc.events.SignActionEvent;
import com.bergerkiller.bukkit.tc.events.SignChangeActionEvent;
import com.bergerkiller.bukkit.tc.signactions.SignActionType;
import com.bergerkiller.bukkit.tc.signactions.TrainCartsSignAction;
import com.bergerkiller.bukkit.tc.utils.SignBuildOptions;
import org.bukkit.Location;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.EntityType;
import java.util.List;
import java.util.stream.DoubleStream;

public class SignActionPSD extends TrainCartsSignAction {

public SignActionPSD () {
	super("psd", "platformdoor", "traindoor", "door");
}

@Override
public void execute (SignActionEvent info) {
	if (!info.isAction(SignActionType.REDSTONE_CHANGE, SignActionType.GROUP_ENTER) || !info.hasRailedMember()) return;

	double trainLength = info.getGroup().parallelStream().flatMapToDouble(
		m -> DoubleStream.of(m.getCartCouplerLength())
	).reduce(
		0, Double::sum
	) + info.getGroup().parallelStream().flatMapToDouble(
		m -> DoubleStream.of(m.getProperties().getModel().getCartLength())
	).reduce(
		0, Double::sum
	);

	// Scan in a circle of diameter trainLength
	double radiusSquared = (trainLength * trainLength) / 4;

	// Parse scan size
	String[] posA = info.getLine(2).split("/");
	String[] posB = info.getLine(3).split("/");
	Location l = info.getAttachedBlock().getLocation();
	//int[] xyz = new int[]{l.getBlockX(), l.getBlockY(), l.getBlockZ()};
	int[] a = new int[]{
		DoorzUtil.parseRelative(posA[0], l.getBlockX()),
		DoorzUtil.parseRelative(posA[1], l.getBlockY()),
		DoorzUtil.parseRelative(posA[2], l.getBlockZ()),
	};
	int[] b = new int[]{
		DoorzUtil.parseRelative(posB[0], l.getBlockX()),
		DoorzUtil.parseRelative(posB[1], l.getBlockY()),
		DoorzUtil.parseRelative(posB[2], l.getBlockZ()),
	};

	// Get current block, and scan from there
	int[] small = new int[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2])};
	int[] large = new int[]{Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])};
	for (int x = small[0]; x <= large[0]; ++x) {
		for (int y = small[1]; y <= large[1]; ++y) {
			for (int z = small[2]; z <= large[2]; ++z) {
				Location newLoc = new Location(l.getWorld(), x, y, z);
				if (newLoc.getBlock().getState() instanceof Sign sign) {
					List<String> lines = DoorzUtil.parseComponents(sign.getSide(Side.FRONT).lines());
					if (newLoc.distanceSquared(l) <= radiusSquared && lines.getFirst().equalsIgnoreCase("[psd]")) {
						executePSDSign(sign, info.isPowered());
					}
				}
			}
		}
	}
}

@Override
public boolean build (SignChangeActionEvent event) {
	return SignBuildOptions.create().setName("train door and platform door opener").setDescription("automatically open train and platform doors").handle(event.getPlayer());
}

private String[] splitOrNull (String s) {
	if (s.isBlank()) return new String[0];
	else return s.split(" ");
}

/**
 * PSD sign format:
 * [psd]
 * <scan height> <player detection radius>
 * <time to open>
 * <open direction>
 */
private void executePSDSign (Sign sign, boolean open) {
	List<String> lines = DoorzUtil.parseComponents(sign.getSide(Side.FRONT).lines());
	if (!lines.getFirst().equalsIgnoreCase("[psd]")) return;

	var l = DoorzUtil.getReferenceBlock(sign).getLocation();
	int x = l.getBlockX();
	int y = l.getBlockY();
	int z = l.getBlockZ();
	var w = l.getWorld();

	if (open) {
		String[] dims = splitOrNull(lines.get(1));
		int scanHeight, radius;
		if (dims.length == 0) {
			scanHeight = 5;
			radius = 48;
		}
		else if (dims.length == 1) {
			scanHeight = Integer.parseInt(dims[0]);
			radius = 48;
		}
		else {
			scanHeight = Integer.parseInt(dims[0]);
			radius = Integer.parseInt(dims[1]);
		}
		long openTicks = DoorzUtil.parseTicks(lines.get(2).trim());
		openTicks = openTicks > 0 && openTicks < 6000L ? openTicks : 6000L;
		var dir = Direction.parse(lines.get(3).trim()).getDirection(DoorzUtil.getSignFacing(sign));

		var location = new Location(w, x, y, z);
		if (w.getNearbyEntities(location, radius, radius, radius, (entity) -> entity.getType() == EntityType.PLAYER).isEmpty()) return;

		for (int i = 1; i <= scanHeight; i++) {
			location.add(0, 1d, 0);
			// open for 5 minutes if no time is set
			DoorzUtil.openDoor(location, dir, openTicks);
			DoorzUtil.flashLamp(location, openTicks);
		}
	}
	else {
		for (int i = 1; i <= 5; i++) {
			var location = new Location(w, x, y + i + 1, z);
			DoorzUtil.closeDoor(location);
			if (DoorzUtil.lamps.contains(location))
				DoorzUtil.flashLamp(location, false);
		}
	}
}
}