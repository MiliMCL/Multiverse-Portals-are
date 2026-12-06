package org.mvplugins.multiverse.portals.destination;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.mvplugins.multiverse.core.destination.DestinationInstance;
import org.mvplugins.multiverse.external.jetbrains.annotations.NotNull;
import org.mvplugins.multiverse.external.jetbrains.annotations.Nullable;
import org.mvplugins.multiverse.external.vavr.control.Option;
import org.mvplugins.multiverse.portals.MVPortal;
import org.mvplugins.multiverse.portals.utils.PortalManager;

import java.util.List;

import static org.mvplugins.multiverse.external.acf.commands.ACFUtil.RANDOM;

public class RandomPortalDestinationInstance extends DestinationInstance<RandomPortalDestinationInstance, RandomPortalDestination>
        implements PortalDestinationResolver {

    private final PortalManager portalManager;
    private final List<String> portalNames;

    public RandomPortalDestinationInstance(
            @NotNull RandomPortalDestination destination,
            @NotNull PortalManager portalManager,
            @NotNull List<String> portalNames) {
        super(destination);
        this.portalManager = portalManager;
        this.portalNames = portalNames;
    }

    @Override
    public @NotNull Option<Location> getLocation(@NotNull Entity teleportee) {
        MVPortal target = selectTargetPortal();
        if (target == null) {
            return Option.none();
        }
        Location location = resolveTargetLocation(target);
        return location == null ? Option.none() : Option.some(location);
    }

    @Override
    public @Nullable MVPortal selectTargetPortal() {
        List<String> names = this.portalNames.isEmpty()
                ? portalManager.getAllPortals().stream().map(MVPortal::getName).toList()
                : this.portalNames;
        if (names.isEmpty()) {
            return null;
        }
        return portalManager.getPortal(names.get(RANDOM.nextInt(names.size())));
    }

    @Override
    public @Nullable Location getTargetAnchor(@NotNull MVPortal target) {
        return PortalDestinationResolver.anchorOf(target);
    }

    @Override
    public @Nullable Location resolveTargetLocation(@NotNull MVPortal target) {
        return target.getSafePlayerSpawnLocation();
    }

    @Override
    public @NotNull Option<Vector> getVelocity(@NotNull Entity teleportee) {
        return Option.none();
    }

    @Override
    public boolean checkTeleportSafety() {
        return true;
    }

    @Override
    public @NotNull Option<String> getFinerPermissionSuffix() {
        return Option.none();
    }

    @Override
    protected @NotNull String serialise() {
        return String.join(",", portalNames);
    }
}
