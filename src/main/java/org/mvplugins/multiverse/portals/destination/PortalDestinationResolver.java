package org.mvplugins.multiverse.portals.destination;

import org.bukkit.Location;
import org.bukkit.World;
import org.mvplugins.multiverse.external.jetbrains.annotations.NotNull;
import org.mvplugins.multiverse.external.jetbrains.annotations.Nullable;
import org.mvplugins.multiverse.portals.MVPortal;
import org.mvplugins.multiverse.portals.PortalLocation;

/**
 * 需要读取目标世界方块才能确定落点的门户目的地。
 *
 * <p>Arbor-re 规定方块只能由所属区域线程读取，而门户事件运行在来源区域线程。实现类把流程拆成两步：
 * 先在不读取方块的前提下选出目标门户并算出“选点锚点”，再由调用方把真正读方块的解析动作投递到
 * 锚点所属的区域线程执行。</p>
 */
public interface PortalDestinationResolver {

    /**
     * 选定目标门户。随机目的地在此完成随机选择，固定目的地直接返回自身门户。
     * 本方法不得读取方块，可在任意线程调用。
     *
     * @return 目标门户，无法选出时返回 {@code null}。
     */
    @Nullable MVPortal selectTargetPortal();

    /**
     * 返回目标门户所在世界中的选点锚点，用于把解析任务投递到正确的区域线程。
     * 本方法不得读取方块，可在任意线程调用。
     *
     * @param target 已选定的目标门户。
     * @return 锚点位置，无法确定时返回 {@code null}。
     */
    @Nullable Location getTargetAnchor(@NotNull MVPortal target);

    /**
     * 解析实际落点。允许读取目标世界的方块，调用方必须已处于该世界对应的区域线程。
     *
     * @param target 已选定的目标门户。
     * @return 落点位置，无法解析时返回 {@code null}。
     */
    @Nullable Location resolveTargetLocation(@NotNull MVPortal target);

    /**
     * 计算门户落点扫描柱的锚点，与 {@link MVPortal#getSafePlayerSpawnLocation()} 的取值口径一致。
     *
     * @param target 目标门户。
     * @return 锚点位置，门户无效或世界未加载时返回 {@code null}。
     */
    static @Nullable Location anchorOf(@NotNull MVPortal target) {
        // 先触发懒加载，再取世界，避免直接读取尚未初始化的 location 字段。
        PortalLocation location = target.getPortalLocation();
        if (!location.isValidLocation()) {
            return null;
        }
        World world = target.getBukkitWorld().getOrNull();
        if (world == null) {
            return null;
        }
        int minX = location.getMinimum().getBlockX();
        int minZ = location.getMinimum().getBlockZ();
        double width = Math.abs(location.getMaximum().getBlockX() - minX) + 1;
        double depth = Math.abs(location.getMaximum().getBlockZ() - minZ) + 1;
        // 与 getSafePlayerSpawnLocation() 一致地使用 int 截断，确保锚点与扫描柱处于同一区块。
        int anchorX = (int) ((width / 2.0) + minX);
        int anchorZ = (int) ((depth / 2.0) + minZ);
        return new Location(world, anchorX, location.getMinimum().getBlockY(), anchorZ);
    }
}
