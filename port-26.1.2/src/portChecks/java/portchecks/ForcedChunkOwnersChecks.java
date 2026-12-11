package portchecks;

import dev.ryanhcode.sable.port.ForcedChunkOwners;
import java.util.ArrayList;
import java.util.UUID;

public final class ForcedChunkOwnersChecks {
    private static void check(boolean pass, String message) { if (!pass) throw new AssertionError(message); }
    public static void main(String[] args) {
        var owners = new ForcedChunkOwners();
        var added = new ArrayList<Long>(); var removed = new ArrayList<Long>();
        var a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        var b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        owners.touch(-42, a, 0, added::add);
        owners.touch(-42, b, 10, added::add);
        check(added.size() == 1, "Two sublevels in one chunk must share a native ticket");
        owners.expire(21, removed::add);
        check(removed.isEmpty(), "An active second owner must keep the chunk ticket");
        owners.touch(-42, b, 30, added::add);
        owners.expire(50, removed::add);
        check(removed.isEmpty(), "A ticket is valid for the full 20 ticks after refresh");
        owners.expire(51, removed::add);
        check(removed.equals(java.util.List.of(-42L)), "Only the last owner may release the ticket");
        owners.touch(-42, a, 52, added::add);
        check(added.size() == 2, "A released chunk must be able to reacquire its ticket");
        var nested = new ForcedChunkOwners(); var nestedAdds = new ArrayList<Long>();
        nested.touch(7, a, 1, key -> { nestedAdds.add(key); nested.touch(key, b, 1, nestedAdds::add); });
        check(nestedAdds.equals(java.util.List.of(7L)), "Activation must be safe if chunk loading re-enters ownership tracking");
        var nestedRemoves = new ArrayList<Long>();
        nested.expire(22, key -> { nestedRemoves.add(key); nested.touch(key, b, 22, nestedAdds::add); });
        check(nestedRemoves.equals(java.util.List.of(7L)) && nestedAdds.size() == 2, "A ticket reacquired during release must reactivate");
        nested.expire(43, nestedRemoves::add);
        check(nestedRemoves.size() == 2, "Reacquired owner must remain tracked");
        System.out.println("Shared chunk ticket ownership checks passed");
    }
}
