package me.rufia.fightorflight;

import com.cobblemon.mod.common.api.moves.Move;
import me.rufia.fightorflight.utils.event.move.FOFMoveEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;


public interface PokemonInterface {
    default int getAttackTime() {
        return 0;
    }


    default void setAttackTime(int val) {
    }

    default int getMaxAttackTime() {
        return 0;
    }


    default void setMaxAttackTime(int val) {
    }

    default boolean usingBeam() {
        return false;
    }


    default boolean usingSound() {
        return false;
    }

    default boolean usingMagic() {
        return false;
    }

    default void setCurrentMove(Move move) {
    }

    default void setCurrentMove(String name) {
    }

    default String getCurrentMove() {
        return null;
    }

    default int getNextCryTime() {
        return 0;
    }

    default void setNextCryTime(int time) {
    }

    default String getCommand() {
        return "";
    }

    default void setCommand(String cmd) {
    }

    default String getCommandData() {
        return "";
    }

    default void setCommandData(String cmdData) {
    }

    default BlockPos getTargetBlockPos() {
        return null;
    }

    default void setTargetBlockPos(BlockPos blockPos) {
    }

    default int getAttackTargetId() {
        return 0;
    }

    default void setAttackTargetId(int id) {
    }

    default int getCapturedBy() {
        return 0;
    }

    default void setCapturedBy(int id) {

    }

    default void refreshMovesList() {
    }

    default void switchMove(Move move) {
    }

    default void tryUsingStatusMoves() {
    }

    default int getAttackMode() {
        return 0;
    }

    default void setAttackMode(int attackMode) {
    }

    default int getMoveDuration() {
        return -1;
    }

    default void setMoveDuration(int duration) {
    }

    default int getMoveDurationOriginal() {
        return -1;
    }

    default void setMoveDurationOriginal(int duration) {
    }

    default LivingEntity getOwnerLastHurt() {
        return null;
    }

    default void setOwnerLastHurt(@Nullable LivingEntity livingEntity) {
    }

    default int getOwnerLastHurtTick() {
        return -1;
    }

    default void addMoveEvent(FOFMoveEvent event){}

    default boolean isCharging() {
        return false;
    }

    default void startCharge(Vec3 direction, double distance, int ticks, LivingEntity target, Move move, boolean passTarget) {
    }

    default void tickCharge() {
    }

    default boolean hasDropChanceBoost() {
        return false;
    }
}
