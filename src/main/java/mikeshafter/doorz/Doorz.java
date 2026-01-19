package mikeshafter.doorz;

import com.bergerkiller.bukkit.tc.signactions.SignAction;
import static mikeshafter.doorz.DoorzUtil.parseComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class Doorz extends JavaPlugin implements Listener {
private final SignActionPSD signActionPSD = new SignActionPSD();

@EventHandler
public void onSignChange (SignChangeEvent event) {
	String t = parseComponent(event.line(0));
	if (t.equalsIgnoreCase("[psd]")) {
		event.getPlayer().sendMessage(Component.text("You have created a PSD sign!"));
	}
}

@Override
public void onEnable () {
	// Plugin startup logic
	SignAction.register(signActionPSD);
	//getServer().getPluginManager().registerEvents(new PSDListener(), this);
}

@Override
public void onDisable () {
	// Plugin shutdown logic
	SignAction.unregister(signActionPSD);

	DoorzUtil.gates.forEach((location, gate) -> gate.closeGate(true));
}
}
