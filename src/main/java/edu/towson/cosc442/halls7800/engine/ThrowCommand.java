package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.combat.Combat;
import edu.towson.cosc442.halls7800.effect.EffectManager;
import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.world.LineOfSight;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;

/**
 * Throws one missile or potion from a pack slot at the nearest visible monster within range. A
 * missile lands under the target (or where its flight stopped) and can be picked up again. A
 * potion never misses and always shatters: harmful kinds affect the monster, other kinds are
 * wasted, and a blocked potion shatters where its flight stopped.
 *
 * @param slot the pack slot index (0 = 'a')
 */
public record ThrowCommand(int slot) implements Command {

    @Override
    public String encode() {
        return "T:" + slot;
    }

    @Override
    public CommandResult execute(GameSession session) {
        Player player = session.player();
        Item item = player.inventory().get(slot);
        if (item == null) {
            return CommandResult.rejected("You don't have that item.");
        }
        if (!(item instanceof ThrownWeapon) && !(item instanceof Potion)) {
            return CommandResult.rejected("That isn't made for throwing.");
        }
        Monster target = nearestTarget(session);
        if (target == null) {
            return CommandResult.rejected("There is nothing in range to throw at.");
        }
        if (item instanceof Potion potion) {
            return throwPotion(session, player, potion, target);
        }
        ThrownWeapon missiles = (ThrownWeapon) item;
        ThrownWeapon one = (ThrownWeapon) player.inventory().removeOne(missiles);
        List<Position> flight = LineOfSight.trajectory(session.floor(), player.position(), target.position(),
                ThrownWeapon.RANGE);
        Position landing = flight.isEmpty() ? player.position() : flight.get(flight.size() - 1);
        if (landing.equals(target.position())) {
            Combat.attackWith(session, player, target, one.profile(player.accuracy()), true);
            session.placeItem(target.position(), one);
        } else {
            session.placeItem(landing, one);
            session.message("The " + one.name(session.identification()) + " falls short.");
        }
        return CommandResult.acted(player.actionCost());
    }

    // ----- potions -----

    /** Turns liquid fire burns a monster, the same as drinking it. */
    public static final int FIRE_TURNS = 4;
    /** Damage per turn from thrown liquid fire. */
    public static final int FIRE_DAMAGE = 2;

    private static CommandResult throwPotion(GameSession session, Player player, Potion potion, Monster target) {
        Potion.Kind kind = potion.kind();
        String name = potion.name(session.identification());
        player.inventory().removeOne(potion);
        List<Position> flight = LineOfSight.trajectory(session.floor(), player.position(), target.position(),
                ThrownWeapon.RANGE);
        Position shattered = flight.isEmpty() ? player.position() : flight.get(flight.size() - 1);
        if (kind == Potion.Kind.LIQUID_FIRE) {
            Hazards.ignite(session, shattered);
        }
        if (!shattered.equals(target.position())) {
            session.message("The " + name + " falls short and shatters.");
            return CommandResult.acted(player.actionCost());
        }

        // same as a dart hit: the monster wakes and turns on the player
        target.alert();
        target.setLastKnownPlayerPosition(player.position());
        session.signal(GameEvent.Type.ATTACK_HIT, target.position());

        EffectType effect = harmfulEffect(kind);
        if (effect == null) {
            session.message("The " + name + " shatters on " + target.object() + ". It's wasted.");
            return CommandResult.acted(player.actionCost());
        }
        EffectManager.Outcome outcome = switch (kind) {
            case POISON -> target.applyEffect(EffectType.POISONED, 6, 2);
            case CONFUSION -> target.applyEffect(EffectType.CONFUSED, 8, 0);
            case BLINDNESS -> target.applyEffect(EffectType.BLINDED, 10, 0);
            default -> target.applyEffect(EffectType.BURNING, FIRE_TURNS, FIRE_DAMAGE);
        };
        boolean affected = outcome == EffectManager.Outcome.APPLIED || outcome == EffectManager.Outcome.STACKED;
        if (!affected) {
            session.message("The " + name + " shatters on " + target.object() + ", but it has no effect.");
            return CommandResult.acted(player.actionCost());
        }
        String prefix = "";
        if (session.currentFloor().isVisible(target.position()) && session.identification().learn(kind)) {
            prefix = "It was a potion of " + kind.displayName() + "! ";
        }
        session.message(prefix + "The potion shatters on " + target.object() + ". " + target.subject() + " "
                + target.verb("are") + " " + effect.adjective() + ".");
        return CommandResult.acted(player.actionCost());
    }

    /** @return the effect a thrown potion of this kind has on a monster, or {@code null} if none */
    private static EffectType harmfulEffect(Potion.Kind kind) {
        return switch (kind) {
            case POISON -> EffectType.POISONED;
            case CONFUSION -> EffectType.CONFUSED;
            case BLINDNESS -> EffectType.BLINDED;
            case LIQUID_FIRE -> EffectType.BURNING;
            default -> null;
        };
    }

    /**
     * @param session the game
     * @return the closest visible monster within throwing range with a clear line, or {@code null}
     */
    static Monster nearestTarget(GameSession session) {
        Position from = session.player().position();
        Monster best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Monster m : session.monsters()) {
            int d = from.distanceTo(m.position());
            if (d <= ThrownWeapon.RANGE && d < bestDistance && session.currentFloor().isVisible(m.position())
                    && LineOfSight.isClear(session.floor(), from, m.position())) {
                best = m;
                bestDistance = d;
            }
        }
        return best;
    }
}
