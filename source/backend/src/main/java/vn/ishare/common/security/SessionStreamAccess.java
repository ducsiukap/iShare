package vn.ishare.common.security;
import java.util.Set;
/** Owner-provided batch authority; no repository or entity crosses into Common. */
public interface SessionStreamAccess {
 record Key(long userId,long sid) {}
 Set<Key> validSessions(Set<Key> candidates);
}
