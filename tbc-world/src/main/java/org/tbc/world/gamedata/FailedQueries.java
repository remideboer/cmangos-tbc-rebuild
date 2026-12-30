package org.tbc.world.gamedata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Notes every error of a connection, also the ones that its user catches and forgets.
 *
 * <p>Changes when: a failure must be noted or reported in another way.
 * <p>Works with: {@link WorldDbPool} (hands out the watched connections), {@link ChosenAbsence} (what may be missing).
 */
final class FailedQueries {
    private static final Logger log = LoggerFactory.getLogger(FailedQueries.class);
    private static final int SQL_SHOWN = 160;
    /** What a watched object hands out is watched too. */
    private static final Set<Class<?>> WATCHED = Set.of(Statement.class, PreparedStatement.class, ResultSet.class);

    private final Set<String> unexpected = Collections.synchronizedSet(new LinkedHashSet<>());
    private final Set<ChosenAbsence> chosen = Collections.synchronizedSet(new LinkedHashSet<>());

    Connection watch(Connection c) {
        return (Connection) watched(Connection.class, c, "");
    }

    void note(String sql, SQLException e) {
        Optional<ChosenAbsence> absence = ChosenAbsence.of(e);
        if (absence.isPresent()) {
            chosen.add(absence.get());
        } else {
            unexpected.add(firstLine(e) + " in: " + shortened(sql));
        }
    }

    void refuseWhenAny() {
        chosen.forEach(a -> log.info("not in this world database: {}. {}", a.name, a.instead));
        List<String> all = List.copyOf(unexpected);
        if (!all.isEmpty()) {
            throw new IllegalStateException("The server does not start. Queries for game content that failed: "
                    + all.size() + "\n  " + String.join("\n  ", all));
        }
    }

    private Object watched(Class<?> type, Object target, String sql) {
        InvocationHandler handler = (proxy, method, args) -> {
            String running = args != null && args[0] instanceof String s && startsQuery(method) ? s : sql;
            Object result;
            try {
                result = method.invoke(target, args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof SQLException failure) {
                    note(running, failure);
                }
                throw e.getCause();
            }
            Class<?> handedOut = method.getReturnType();
            return result != null && WATCHED.contains(handedOut) ? watched(handedOut, result, running) : result;
        };
        return Proxy.newProxyInstance(FailedQueries.class.getClassLoader(), new Class<?>[] {type}, handler);
    }

    private static boolean startsQuery(Method method) {
        return method.getName().startsWith("prepare") || method.getName().startsWith("execute");
    }

    /** The driver of H2 puts the whole query behind the first line. */
    static String firstLine(SQLException e) {
        return String.valueOf(e.getMessage()).lines().findFirst().orElse("");
    }

    private static String shortened(String sql) {
        return sql.length() <= SQL_SHOWN ? sql : sql.substring(0, SQL_SHOWN) + "...";
    }
}
