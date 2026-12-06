package org.mvplugins.multiverse.portals.commands;

import org.bukkit.Bukkit;
import org.jvnet.hk2.annotations.Contract;
import org.mvplugins.multiverse.core.command.MultiverseCommand;
import org.mvplugins.multiverse.core.utils.Schedulers;
import org.mvplugins.multiverse.external.acf.commands.annotation.CommandAlias;

/**
 * Base class for all portal commands
 */
@Contract
@CommandAlias("mvp")
public abstract class PortalsCommand extends MultiverseCommand {

    /**
     * 判定当前是否处于区域 tick 线程（Arbor-re/Folia）。
     *
     * <p>Arbor-re 中 {@code Bukkit.isPrimaryThread()} 对任意 tick 线程都为真，无法区分全局 tick 与区域 tick。
     * 这里反射探测 {@code RegionizedServer.isGlobalTickThread()}：当它为 false 且当前是 tick 线程时，
     * 说明命令运行在玩家所属区域的区域线程上，需要推迟到全局 tick 执行。</p>
     *
     * @return 当前是区域 tick 线程时返回 true。
     */
    protected static boolean isRegionTickThread() {
        try {
            Object result = Class.forName("io.papermc.paper.threadedregions.RegionizedServer")
                    .getMethod("isGlobalTickThread")
                    .invoke(null);
            return !(result instanceof Boolean && (Boolean) result) && Bukkit.isPrimaryThread();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // 非 Folia/Arbor 平台或类缺失时，按普通 Paper 语义处理。
            return false;
        }
    }

    /**
     * 把命令体推迟一个 tick 到全局 tick 线程执行。
     *
     * @param commandBody 需要在全局 tick 执行的命令体。
     */
    protected static void runOnGlobalTick(Runnable commandBody) {
        Schedulers.submit(commandBody);
    }
}
