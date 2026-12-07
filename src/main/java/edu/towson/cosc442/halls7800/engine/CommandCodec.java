package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.progression.Perk;
import edu.towson.cosc442.halls7800.world.Direction;

/**
 * Converts recorded tokens back into actions. A run recording is a list of tokens, one per player
 * action, in the order they happened.
 *
 * <p>Timed commands use the token from {@link Command#encode()}. Instant menu actions, which
 * are not commands, use these tokens:
 * <ul>
 *   <li>{@code BUY:n} / {@code SELL:n} — shop purchase or sale</li>
 *   <li>{@code PERK:NAME} — perk choice</li>
 *   <li>{@code SHOP:CLOSE} — leaving the shop screen</li>
 * </ul>
 */
public final class CommandCodec {

    private CommandCodec() {
    }

    /**
     * Decodes a timed-command token.
     *
     * @param token a token such as "M:NORTH", "W" or "U:3"
     * @return the command, or {@code null} if the token is a menu action instead
     * @throws IllegalArgumentException if the token is malformed
     */
    public static Command decode(String token) {
        if (token == null) {
            throw new IllegalArgumentException("Malformed token 'null'");
        }
        String[] parts = token.trim().split(":", 2);
        String arg = parts.length > 1 ? parts[1] : null;
        return switch (parts[0]) {
            case "M" -> new MoveCommand(direction(token, arg));
            case "W" -> new WaitCommand();
            case "F" -> new SearchCommand();
            case "G" -> new PickUpCommand();
            case "S" -> stairs(token, arg);
            case "X" -> new CloseDoorCommand("*".equals(arg) ? null : direction(token, arg));
            case "R" -> new DropCommand(number(token, arg));
            case "U" -> new UseItemCommand(number(token, arg));
            case "T" -> new ThrowCommand(number(token, arg));
            case "BUY", "SELL", "PERK", "SHOP" -> null;
            default -> throw new IllegalArgumentException("Unknown token '" + token + "'");
        };
    }

    /**
     * Applies one recorded token to a session: submits it if it is a command, or performs the
     * menu action it names.
     *
     * @param session the game
     * @param token the recorded token
     * @throws IllegalArgumentException if the token is malformed
     */
    public static void apply(GameSession session, String token) {
        Command command = decode(token);
        if (command != null) {
            session.submit(command);
            return;
        }
        String[] parts = token.trim().split(":", 2);
        String arg = parts.length > 1 ? parts[1] : null;
        switch (parts[0]) {
            case "BUY" -> session.buy(number(token, arg));
            case "SELL" -> session.sell(number(token, arg));
            case "PERK" -> session.choosePerk(perk(token, arg));
            case "SHOP" -> {
                if (!"CLOSE".equals(arg)) {
                    throw malformed(token, null);
                }
                session.closeShop();
            }
            default -> throw new IllegalArgumentException("Unknown token '" + token + "'");
        }
    }

    private static Command stairs(String token, String arg) {
        if ("D".equals(arg)) {
            return StairsCommand.descend();
        }
        if ("U".equals(arg)) {
            return StairsCommand.ascend();
        }
        throw malformed(token, null);
    }

    private static Direction direction(String token, String arg) {
        if (arg == null) {
            throw malformed(token, null);
        }
        try {
            return Direction.valueOf(arg);
        } catch (IllegalArgumentException e) {
            throw malformed(token, e);
        }
    }

    private static int number(String token, String arg) {
        if (arg == null) {
            throw malformed(token, null);
        }
        try {
            return Integer.parseInt(arg);
        } catch (NumberFormatException e) {
            throw malformed(token, e);
        }
    }

    private static Perk perk(String token, String arg) {
        if (arg == null) {
            throw malformed(token, null);
        }
        try {
            return Perk.valueOf(arg);
        } catch (IllegalArgumentException e) {
            throw malformed(token, e);
        }
    }

    private static IllegalArgumentException malformed(String token, Exception cause) {
        return new IllegalArgumentException("Malformed token '" + token + "'", cause);
    }
}
