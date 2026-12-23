package data.scripts.combat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.List;

public class healingSystem extends BaseShipSystemScript {

    int arcs = 10;
    public static float totalHeal = 5000;
    float armorHealMulti = 0.25f;
    public static float range = 1500;
    public Color arcColor = new Color(70, 203, 0, 255);

    float healPerArc = totalHeal / arcs;
    int arcsShot = 0;

    boolean doOnce = true;
    float arcFrequency = 0;
    float arcAmount = 0f;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        ShipAPI ship = (ShipAPI) stats.getEntity();

        boolean player = ship == Global.getCombatEngine().getPlayerShip();
        float amount = Global.getCombatEngine().getElapsedInLastFrame();
        if (Global.getCombatEngine().isPaused()) {
            amount = 0;
        }

        switch (state) {
            case ACTIVE:
                if (doOnce) {
                    arcFrequency = arcs / ship.getSystem().getChargeActiveDur();
                    doOnce = false;
                }
                arcAmount += arcFrequency * amount;

                while (arcAmount >= 1 /*&& powerCollected > powerPerArc*/) {
                    arcAmount--;
                    arcsShot++;
                    ShipAPI target = null;
                    ShipAPI shipTarget = ship.getShipTarget();
                    if (shipTarget != null && !shipTarget.isHulk() && ship.getOwner() == shipTarget.getOwner() && MathUtils.isWithinRange(shipTarget, ship.getLocation(), range)) {
                        target = ship.getShipTarget();
                    } else {
                        List<ShipAPI> allies = AIUtils.getNearbyAllies(ship, range);
                        if (allies.isEmpty()) break;
                        Vector2f searchPos = ship.getLocation();
                        if (player)
                            searchPos = CombatUtils.toWorldCoordinates(new Vector2f(Mouse.getX(), Mouse.getY()));

                        float targetDistance = Float.MAX_VALUE;
                        for (ShipAPI ally : allies) {
                            if (ally.getHullLevel() < 1 || missingArmor(ally)) {
                                float distance = MathUtils.getDistanceSquared(ally.getLocation(), searchPos);
                                if (distance < targetDistance) {
                                    target = ally;
                                    targetDistance = distance;
                                }
                            }
                        }
                    }
                    if (target == null) return;
                    Vector2f from = new Vector2f(ship.getLocation());

                    EmpArcEntityAPI arc;
                    EmpArcEntityAPI.EmpArcParams params = new EmpArcEntityAPI.EmpArcParams();
                    params.segmentLengthMult = 5f;
                    params.zigZagReductionFactor = 0.5f;
                    params.maxZigZagMult = 2f;
                    params.fadeOutDist = 0f;
                    //params.minFadeOutMult = 1000f;
                    //			params.flickerRateMult = 0.7f;
                    params.flickerRateMult = 0.3f;
                    //			params.flickerRateMult = 0.05f;
                    //			params.glowSizeMult = 3f;

                    float dist = Misc.getDistance(from, target.getLocation());
                    float fraction = Math.min(0.33f, 300f / dist);
                    params.brightSpotFullFraction = fraction;
                    params.brightSpotFadeFraction = fraction;

                    float arcSpeed = 5000;
                    params.movementDurOverride = Math.max(0.05f, dist / arcSpeed);

                    Global.getCombatEngine().spawnEmpArcVisual(from,
                            ship,
                            target.getLocation(),
                            target,
                            10,
                            arcColor,
                            Color.WHITE,
                            params).setSingleFlickerMode(true);
                    Global.getSoundPlayer().playSound("tachyon_lance_emp_impact",1,0.25f,target.getLocation(),target.getVelocity());

                    if (target.getHitpoints() + healPerArc < target.getMaxHitpoints()) {
                        target.setHitpoints(Math.min(target.getHitpoints() + healPerArc, target.getMaxHitpoints()));
                    } else {
                        float healLeft = (target.getHitpoints() + healPerArc - target.getMaxHitpoints()) * armorHealMulti;
                        int damagedCells = 0;
                        target.setHitpoints(target.getMaxHitpoints());
                        float maxArmor = target.getArmorGrid().getMaxArmorInCell();
                        for (float[] row : target.getArmorGrid().getGrid()) {
                            for (float cell : row) {
                                if (cell < maxArmor) {
                                    damagedCells++;
                                }
                            }
                        }
                        //debug stuff
                        //Global.getLogger(healingSystem.class).info("max:" + maxArmor);
                        //Global.getLogger(healingSystem.class).info("damaged cells:" + damagedCells);
                        //Global.getLogger(healingSystem.class).info("heal for each:" + healLeft / damagedCells);
                        for (int row = 0; row < target.getArmorGrid().getGrid().length; row++) {
                            for (int column = 0; column < target.getArmorGrid().getGrid()[row].length; column++) {
                                if (target.getArmorGrid().getArmorValue(row, column) < maxArmor) {
                                    float toRestore = Math.min(healLeft / damagedCells, maxArmor - target.getArmorGrid().getArmorValue(row, column));
                                    //Global.getLogger(healingSystem.class).info(target.getArmorGrid().getArmorValue(row, column) + "/" + toRestore);
                                    target.getArmorGrid().setArmorValue(row, column, target.getArmorGrid().getArmorValue(row, column) + toRestore);
                                    healLeft -= toRestore;
                                    damagedCells--;
                                }
                            }
                        }
                    }
                }
                break;
            case OUT:
                arcAmount = 0f;
                doOnce = true;
                break;
        }
    }

    public static boolean missingArmor(ShipAPI target){
        float maxArmor = target.getArmorGrid().getMaxArmorInCell();
        for (float[] row : target.getArmorGrid().getGrid()) {
            for (float cell : row) {
                if (cell < maxArmor) {
                    return true;
                }
            }
        }
        return false;
    }
}
