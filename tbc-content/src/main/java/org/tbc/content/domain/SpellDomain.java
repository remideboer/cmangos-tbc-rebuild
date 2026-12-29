package org.tbc.content.domain;

import org.tbc.content.compile.CompileContext;
import org.tbc.content.compile.ContentDelta;
import org.tbc.content.dbc.DbcBinding;
import org.tbc.content.dbc.WdbcFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Patches Spell.dbc client fields and optional spell_template SQL. A new spell for a class trainer also gets its row in
 * SkillLineAbility.dbc: the 8606 client shows nothing there without one (docs/features/free-equipment-and-proficiency.md).
 */
public final class SpellDomain implements ContentDomain {
    /** A new spell starts as a copy of this one. */
    private static final String CLONE_OF = "CloneOf";
    private static final String SKILL_LINE = "SkillLineAbility";

    @Override
    public String kind() {
        return "spell";
    }

    @Override
    public void apply(ContentDelta delta, CompileContext ctx) {
        Map<String, Map<String, Object>> client = delta.client();
        if (!client.isEmpty()) {
            for (var dbcEntry : client.entrySet()) {
                String dbcName = dbcEntry.getKey();
                if (SKILL_LINE.equalsIgnoreCase(dbcName)) {
                    skillLine(delta, ctx, dbcEntry.getValue());
                    continue;
                }
                if (!"Spell".equalsIgnoreCase(dbcName)) {
                    throw new IllegalArgumentException(delta.source()
                            + ": spell kind only supports client.Spell and client.SkillLineAbility (got client." + dbcName + ")");
                }
                DbcBinding binding = ctx.requireBinding("Spell");
                WdbcFile dbc = ctx.requireDbc("Spell");
                Object template = dbcEntry.getValue().get(CLONE_OF);
                if (template != null) {
                    dbc.cloneRecord(((Number) template).intValue(), delta.id());
                }
                for (var fieldEntry : dbcEntry.getValue().entrySet()) {
                    if (CLONE_OF.equals(fieldEntry.getKey())) {
                        continue;
                    }
                    dbc.setField(binding, delta.id(), fieldEntry.getKey(), fieldEntry.getValue());
                }
                ctx.markTouched("Spell");
            }
        }
        Map<String, Object> server = delta.server();
        if (!server.isEmpty()) {
            ctx.addSql(buildUpdate(delta.id(), server, delta.source()));
        }
    }

    private static void skillLine(ContentDelta delta, CompileContext ctx, Map<String, Object> fields) {
        DbcBinding binding = ctx.requireBinding(SKILL_LINE);
        WdbcFile dbc = ctx.requireDbc(SKILL_LINE);
        dbc.appendEmptyRecord(delta.id());
        dbc.setField(binding, delta.id(), "Spell", delta.id());
        for (Map.Entry<String, Object> field : fields.entrySet()) {
            dbc.setField(binding, delta.id(), field.getKey(), field.getValue());
        }
        ctx.markTouched(SKILL_LINE);
    }

    public static String buildUpdate(int id, Map<String, Object> server, String source) {
        List<String> sets = new ArrayList<>();
        for (var e : server.entrySet()) {
            String col = e.getKey();
            if (!col.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                throw new IllegalArgumentException(source + ": bad SQL column '" + col + "'");
            }
            sets.add("`" + col + "`=" + sqlLiteral(e.getValue()));
        }
        return "-- " + source + "\nUPDATE `spell_template` SET "
                + String.join(", ", sets) + " WHERE `Id`=" + id + ";";
    }

    private static String sqlLiteral(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Number n) {
            return n.toString();
        }
        if (value instanceof Boolean b) {
            return b ? "1" : "0";
        }
        String s = String.valueOf(value).replace("\\", "\\\\").replace("'", "''");
        return "'" + s + "'";
    }

    /** After all deltas, compact string blocks for touched Spell.dbc. */
    public static void finish(CompileContext ctx) {
        if (!ctx.touchedDbcs().stream().anyMatch(n -> n.equalsIgnoreCase("Spell"))) {
            return;
        }
        DbcBinding binding = ctx.requireBinding("Spell");
        WdbcFile dbc = ctx.requireDbc("Spell");
        dbc.rebuildStringBlock(binding);
    }
}
