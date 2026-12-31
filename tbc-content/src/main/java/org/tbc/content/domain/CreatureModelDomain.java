package org.tbc.content.domain;

import org.tbc.content.compile.CompileContext;
import org.tbc.content.compile.ContentDelta;
import org.tbc.content.dbc.DbcBinding;
import org.tbc.content.dbc.WdbcFile;
import org.tbc.content.mpq.SkinOnlyModel;

import java.io.IOException;
import java.util.Map;

/**
 * A creature model of the client under a display id of its own, to give it another size or skin.
 * With a Model part the client also gets a copy of the model without its load. That one comes from the archives of
 * the client; without those the delta is skipped.
 */
public final class CreatureModelDomain implements ContentDomain {
    private static final String MODEL = "CreatureModelData";
    private static final String DISPLAY = "CreatureDisplayInfo";

    @Override
    public String kind() {
        return "creaturemodel";
    }

    @Override
    public void apply(ContentDelta delta, CompileContext ctx) {
        boolean ownModel = delta.client().containsKey("Model");
        if (ownModel && !ctx.hasClientData()) {
            System.err.println("content: no client Data folder, " + delta.source() + " is not in the patch");
            return;
        }
        row(delta, ctx, MODEL);
        if (ownModel) {
            set(delta, ctx, MODEL, "ModelName", addModel(delta, ctx).replaceFirst("(?i)\\.m2$", ".mdx"));
        }
        row(delta, ctx, DISPLAY);
        set(delta, ctx, DISPLAY, "ModelID", delta.id());
    }

    private static String addModel(ContentDelta delta, CompileContext ctx) {
        String source = text(delta, "Model", "Source");
        String target = text(delta, "Model", "Target");
        try {
            ctx.addClientFile(target, SkinOnlyModel.of(ctx.readClientFile(source)));
        } catch (IOException e) {
            throw new IllegalStateException(delta.source() + ": " + source + ": " + e.getMessage(), e);
        }
        return target;
    }

    private static void row(ContentDelta delta, CompileContext ctx, String name) {
        DbcBinding binding = ctx.requireBinding(name);
        WdbcFile dbc = ctx.requireDbc(name);
        dbc.cloneRecord(Integer.parseInt(text(delta, name, "CloneOf")), delta.id());
        for (Map.Entry<String, Object> e : delta.client().get(name).entrySet()) {
            if (!"CloneOf".equals(e.getKey())) {
                dbc.setField(binding, delta.id(), e.getKey(), e.getValue());
            }
        }
    }

    private static void set(ContentDelta delta, CompileContext ctx, String name, String field, Object value) {
        ctx.requireDbc(name).setField(ctx.requireBinding(name), delta.id(), field, value);
    }

    private static String text(ContentDelta delta, String part, String field) {
        Object value = delta.client().getOrDefault(part, Map.of()).get(field);
        if (value == null) {
            throw new IllegalArgumentException(delta.source() + ": creaturemodel kind requires client." + part + "." + field);
        }
        return String.valueOf(value);
    }
}
