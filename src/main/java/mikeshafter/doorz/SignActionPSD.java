package mikeshafter.doorz;
import com.bergerkiller.bukkit.tc.Direction;
import com.bergerkiller.bukkit.tc.events.SignActionEvent;
import com.bergerkiller.bukkit.tc.events.SignChangeActionEvent;
import com.bergerkiller.bukkit.tc.signactions.SignActionType;
import com.bergerkiller.bukkit.tc.signactions.TrainCartsSignAction;
import com.bergerkiller.bukkit.tc.utils.SignBuildOptions;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.GlassPane;
import org.bukkit.block.sign.Side;
import java.util.List;
import java.util.stream.DoubleStream;

public class SignActionPSD extends TrainCartsSignAction {

public SignActionPSD () {
	super("psd", "platformdoor", "traindoor", "door");
}

@Override
public void execute (SignActionEvent info) {
	if (!info.isAction(SignActionType.REDSTONE_CHANGE, SignActionType.GROUP_ENTER, SignActionType.GROUP_LEAVE) || !info.hasRailedMember()) return;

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
					if (newLoc.distanceSquared(l) <= radiusSquared && lines.get(0).equalsIgnoreCase("[psd]")) {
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

/**
 * PSD sign format:
 * [psd]
 * <scan height> <player detection radius>
 * <time to open>
 * <open direction>
 */
private void executePSDSign (Sign sign, boolean open) {
	List<String> lines = DoorzUtil.parseComponents(sign.getSide(Side.FRONT).lines());
	if (!lines.get(0).equalsIgnoreCase("[psd]")) return;

	var l = DoorzUtil.getReferenceBlock(sign).getLocation();
	int x = l.getBlockX();
	int y = l.getBlockY();
	int z = l.getBlockZ();
	var w = l.getWorld();

	if (open) {
		String[] dims = lines.get(1).split(" ");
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

		for (int i = 1; i <= scanHeight; i++) {
			var location = new Location(w, x, y + i, z);
			// open for 5 minutes if no time is set
			DoorzUtil.openDoor(location, dir, openTicks, radius);

			// TODO: if openticks > 0 but the door is closed before the timer ends, DO NOT continue with flashLamp(location, openTicks)!!!
			if (openTicks > 0) {flashLamp(location, openTicks);}
			else {flashLamp(location, true);}
		}
	}
	else {
		for (int i = 1; i <= 5; i++) {
			var location = new Location(w, x, y + i, z);
			location.add(0d, 1d, 0d);
			DoorzUtil.closeDoor(location);
			flashLamp(location, false);
		}
	}
}

private void flashLamp (Location location, long openTicks) {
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
		}, 45);

		// closing
		var close = Bukkit.getScheduler().runTaskTimer(Doorz.getPlugin(Doorz.class), flashClose, openTicks + 45, 5);
		Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), close::cancel, openTicks + 85);
		Bukkit.getScheduler().runTaskLater(Doorz.getPlugin(Doorz.class), () -> {
			lightable.setLit(false);
			block.setBlockData(lightable);
		}, openTicks + 90);
	}
}

private void flashLamp (Location location, boolean endOn) {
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
		}, 45);
	}
}
}
