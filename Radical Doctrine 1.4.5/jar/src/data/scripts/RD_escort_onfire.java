package data.scripts;

import com.fs.starfarer.api.Global;
//Credit to Bananno for lending this script, I'm an absolute shitcoder and this is way better than what I had rigged up on my own -Author
//Additional fun polishing by me, kisses y'all *3* -Daddy Dark

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.mission.FleetSide;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.combat.ai.BasicShipAI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;

import com.fs.starfarer.combat.entities.Ship;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

public class RD_escort_onfire implements OnFireEffectPlugin, EveryFrameWeaponEffectPlugin {

	protected IntervalUtil interval = new IntervalUtil(2f, 0f);
	
    public String getVariantToSpawn(){
        return "RD_pod_refit";
    }
    private final List<ShipAPI> spawnedShips = new ArrayList<>();
    private static final int MAX_SHIPS = 8;

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        //Even empty advence needs to exist for onFire to be called without attaching it to a specific projectile
        spawnedShips.removeIf(s -> !s.isAlive() || !engine.isEntityInPlay(s));

        boolean isPlayer = weapon.getShip() == engine.getPlayerShip();

        if (!isPlayer && spawnedShips.size() >= MAX_SHIPS) { //Prevents AI from firing it when limit has been reached
            weapon.setForceNoFireOneFrame(true);
        }
    }

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        ShipAPI ship = weapon.getShip();

        if (ship.getOwner() == 100) {
            engine.removeEntity(projectile);
            return;
        }

        // Limit to 4 active ships per weapon
        if (spawnedShips.size() >= MAX_SHIPS) {
            engine.removeEntity(projectile);
            return;
        }

        CombatFleetManagerAPI FleetManager = engine.getFleetManager(ship.getOwner());
        FleetManager.setSuppressDeploymentMessages(true);
        FleetSide fleetSide = FleetSide.values()[ship.getOwner()];
        ShipAPI spawnedShip = spawnShipOrWingDirectly(getVariantToSpawn(), fleetSide, 0.55f, projectile.getLocation(), projectile.getFacing());
        spawnedShip.getVelocity().set(projectile.getVelocity());
        spawnedShip.setCollisionClass(CollisionClass.FIGHTER);
        spawnedShip.setName(Global.getSector().getFaction(Factions.PIRATES).pickRandomShipName());

        // Add it to this weapon's tracked list
        spawnedShips.add(spawnedShip);
        engine.removeEntity(projectile);
        FleetManager.setSuppressDeploymentMessages(false);
    }


    public static ShipAPI spawnShipOrWingDirectly(String variantId, FleetSide side, float combatReadiness,
                                                  Vector2f location, float facing)
    {
        // Create the ship, set its stats and spawn it on the combat map
        FleetMemberAPI member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, variantId);
        member.setOwner(side.ordinal());
        member.getCrewComposition().addCrew(member.getNeededCrew());
        ShipAPI ship = Global.getCombatEngine().getFleetManager(side)
                .spawnFleetMember(member, location, facing, 0f);
        ship.setCRAtDeployment(combatReadiness);
        ship.setCurrentCR(combatReadiness);
        ship.setOwner(side.ordinal());
        ShipAIConfig config = new ShipAIConfig();
        config.personalityOverride = Personalities.RECKLESS;
        config.backingOffWhileNotVentingAllowed = false;
        // ship.setShipAI(new BasicShipAI((Ship) ship, config)); //A little janky, needed if you want to spawn a fighter in the same way we do, could possibly break on game update
        ship.getShipAI().forceCircumstanceEvaluation();
        return ship;
    }

}
