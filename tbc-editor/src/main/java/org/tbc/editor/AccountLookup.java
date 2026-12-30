package org.tbc.editor;

import java.util.List;

/** Finds accounts by name or number. {@link JdbcAccountLookup} for real, {@link MemoryAccountLookup} in tests. */
public interface AccountLookup {
    List<AccountRef> list();

    AccountRef findById(int id);
}
