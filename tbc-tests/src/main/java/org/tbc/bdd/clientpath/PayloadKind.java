package org.tbc.bdd.clientpath;

/** How to build the C2S body for a reaction (see movement.md / packet files). */
public enum PayloadKind {
    /** MSG_MOVE_TELEPORT_ACK C2S: raw u64 guid + u32 counter + u32 time. */
    TELEPORT_ACK,
    /** MSG_MOVE_WORLDPORT_ACK: empty. */
    WORLDPORT_ACK,
    /** CMSG_FORCE_MOVE_ROOT_ACK: raw guid + counter + MovementInfo at player. */
    FORCE_ROOT_ACK,
    /** CMSG_FORCE_MOVE_UNROOT_ACK: raw guid + counter + MovementInfo at player. */
    FORCE_UNROOT_ACK,
    /** Empty C2S payload. */
    EMPTY;

    static PayloadKind parse(String token) {
        return switch (token.trim().toLowerCase()) {
            case "teleport_ack" -> TELEPORT_ACK;
            case "worldport_ack" -> WORLDPORT_ACK;
            case "force_root_ack" -> FORCE_ROOT_ACK;
            case "force_unroot_ack" -> FORCE_UNROOT_ACK;
            case "empty" -> EMPTY;
            default -> throw new IllegalArgumentException("unknown payload kind: " + token);
        };
    }
}
