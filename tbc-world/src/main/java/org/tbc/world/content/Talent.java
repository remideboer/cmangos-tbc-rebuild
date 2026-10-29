package org.tbc.world.content;

public record Talent(int id, int tab, int row, int col, int rank0, int rank1, int rank2, int rank3, int rank4,
                     int dependsOn, int dependsOnRank, int dependsOnSpell) {
    public int rank(int i) {
        return switch (i) {
            case 0 -> rank0;
            case 1 -> rank1;
            case 2 -> rank2;
            case 3 -> rank3;
            case 4 -> rank4;
            default -> 0;
        };
    }
}
