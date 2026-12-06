package org.mvplugins.multiverse.portals.action.types;

import com.dumptruckman.minecraft.util.Logging;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Vehicle;
import org.mvplugins.multiverse.core.destination.DestinationInstance;
import org.mvplugins.multiverse.core.locale.message.Message;
import org.mvplugins.multiverse.core.locale.message.MessageReplacement.Replace;
import org.mvplugins.multiverse.core.teleportation.AsyncSafetyTeleporter;
import org.mvplugins.multiverse.core.teleportation.PassengerMode;
import org.mvplugins.multiverse.core.teleportation.PassengerModes;
import org.mvplugins.multiverse.core.utils.Schedulers;
import org.mvplugins.multiverse.core.utils.result.Attempt;
import org.mvplugins.multiverse.external.jetbrains.annotations.NotNull;
import org.mvplugins.multiverse.portals.MVPortal;
import org.mvplugins.multiverse.portals.action.ActionFailureReason;
import org.mvplugins.multiverse.portals.action.ActionHandler;
import org.mvplugins.multiverse.portals.destination.PortalDestinationResolver;
import org.mvplugins.multiverse.portals.locale.MVPi18n;


final class MultiverseDestinationActionHandler extends ActionHandler<MultiverseDestinationActionHandlerType, MultiverseDestinationActionHandler> {

    private final AsyncSafetyTeleporter teleporter;
    private final DestinationInstance<?, ?> destinationInstance;

    MultiverseDestinationActionHandler(MultiverseDestinationActionHandlerType handlerType,
                                       AsyncSafetyTeleporter teleporter,
                                       DestinationInstance<?, ?> destinationInstance) {
        super(handlerType);
        this.teleporter = teleporter;
        this.destinationInstance = destinationInstance;
    }

    @Override
    public @NotNull Attempt<Void, ActionFailureReason> runAction(@NotNull MVPortal portal, @NotNull Entity entity) {
        // 门户类目的地的落点需要读取目标世界方块，而本方法运行在来源区域线程。先把选点与实际解析拆开：
        // 锚点计算不读方块，解析则通过 onRegionAsync 投递到目标世界所属区域线程，避免跨区域读方块或阻塞等待。
        if (destinationInstance instanceof PortalDestinationResolver resolver
                && resolveOnTargetRegion(portal, entity, resolver)) {
            return Attempt.success(null);
        }
        teleportToDestination(portal, entity, destinationInstance);
        return Attempt.success(null);
    }

    /**
     * 尝试在目标区域线程上解析门户落点并传送。
     *
     * @return 已成功投递区域任务时返回 true；否则返回 false，调用方回退到原有同步路径。
     */
    private boolean resolveOnTargetRegion(
            @NotNull MVPortal portal,
            @NotNull Entity entity,
            @NotNull PortalDestinationResolver resolver
    ) {
        MVPortal target = resolver.selectTargetPortal();
        Location anchor = target == null ? null : resolver.getTargetAnchor(target);
        if (target == null || anchor == null || anchor.getWorld() == null) {
            Logging.warning("Unable to determine target region for portal destination of '%s'", entity.getName());
            return false;
        }
        Schedulers.onRegionAsync(anchor.getWorld(), anchor,
                () -> resolver.resolveTargetLocation(target),
                location -> {
                    if (location != null) {
                        teleportToLocation(portal, entity, location);
                    } else {
                        Logging.warning("Unable to resolve a safe portal destination for '%s' in world '%s'",
                                entity.getName(), anchor.getWorld().getName());
                    }
                },
                () -> Logging.warning("Timed out resolving portal destination for '%s' in world '%s'",
                        entity.getName(), anchor.getWorld().getName()));
        return true;
    }

    private void teleportToLocation(@NotNull MVPortal portal, @NotNull Entity entity, @NotNull Location location) {
        teleporter.to(location)
                .checkSafety(portal.getCheckDestinationSafety() && destinationInstance.checkTeleportSafety())
                .passengerMode(passengerModeFor(portal, entity))
                .teleportSingle(entity)
                .onFailure(reason -> Logging.warning(
                        "Failed to teleport entity '%s' to destination '%s'. Reason: %s",
                        entity.getName(), destinationInstance, reason)
                );
    }

    private void teleportToDestination(
            @NotNull MVPortal portal,
            @NotNull Entity entity,
            @NotNull DestinationInstance<?, ?> destination
    ) {
        teleporter.to(destination)
                .checkSafety(portal.getCheckDestinationSafety() && destination.checkTeleportSafety())
                .passengerMode(passengerModeFor(portal, entity))
                .teleportSingle(entity)
                .onFailure(reason -> Logging.warning(
                        "Failed to teleport entity '%s' to destination '%s'. Reason: %s",
                        entity.getName(), destination, reason)
                );
    }

    @Override
    public @NotNull Message actionDescription(Entity entity) {
        return Message.of(MVPi18n.ACTION_MULTIVERSEDESTINATION_DESCRIPTION,
                Replace.DESTINATION.with(destinationInstance.toString()));
    }

    private PassengerMode passengerModeFor(MVPortal portal, Entity entity) {
        if (entity instanceof Vehicle) {
            return PassengerModes.RETAIN_ALL;
        }
        return portal.getTeleportNonPlayers() ? PassengerModes.RETAIN_ALL : PassengerModes.DISMOUNT_VEHICLE;
    }

    @Override
    public @NotNull String serialise() {
        return destinationInstance.toString();
    }
}
