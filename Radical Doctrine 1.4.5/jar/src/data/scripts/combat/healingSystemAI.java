package data.scripts.combat;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static data.scripts.combat.healingSystem.range;
import static data.scripts.combat.healingSystem.totalHeal;

public class healingSystemAI implements ShipSystemAIScript {

    float fluxCost = 0;
    ShipAPI ship;

    float missingOmSingleMultiSingle = 0.6f;
    float missingOmSingleMulti = 0.9f;

    private final IntervalUtil timer = new IntervalUtil(1f, 1.5f);


    @Override
    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        fluxCost = system.getFluxPerUse();
        this.ship = ship;
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        timer.advance(amount);
        if (!ship.getSystem().canBeActivated() || !timer.intervalElapsed()) return;
        if (fluxCost < ship.getMaxFlux() - ship.getCurrFlux()) {
            List<ShipAPI> allies = AIUtils.getNearbyAllies(ship, range * 0.9f);
            if (allies.isEmpty()) return;
            float HPMissingInRange = 0;
            for (ShipAPI ally : allies) {
                float missing = ally.getMaxHitpoints() - ally.getHitpoints() + missingArmor(ally);
                HPMissingInRange += missing;
                if (HPMissingInRange >= totalHeal * missingOmSingleMulti || missing >= totalHeal * missingOmSingleMultiSingle || ally.getHullLevel() <= 0.35) {
                    ship.useSystem();
                    return;
                }
            }
        }
    }

    float missingArmor(ShipAPI target) {
        float maxArmor = target.getArmorGrid().getMaxArmorInCell();
        float missing = 0;
        for (float[] row : target.getArmorGrid().getGrid()) {
            for (float cell : row) {
                missing += maxArmor - cell;
            }
        }
        return missing;
    }
}
