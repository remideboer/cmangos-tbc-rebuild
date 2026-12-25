#!/bin/bash
# auth: something listens on the port. No connection: auth writes one log line for each.
# world: it accepts a connection and sends its first packet, SMSG_AUTH_CHALLENGE.
set -e
case "$1" in
  auth)
    # State 0A is LISTEN.
    awk -v port="$(printf ':%04X' 3724)" '$4 == "0A" && substr($2, length($2) - 4) == port { found = 1 }
        END { exit !found }' /proc/net/tcp /proc/net/tcp6
    ;;
  world)
    exec 3<>/dev/tcp/127.0.0.1/8085
    # Two bytes size, then opcode 0x01EC in little-endian order.
    header=$(head -c 4 <&3 | od -An -tx1 | tr -d ' \n')
    [ "${header:4}" = "ec01" ]
    ;;
  *) exit 2 ;;
esac
