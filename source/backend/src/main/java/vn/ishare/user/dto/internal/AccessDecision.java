package vn.ishare.user.dto.internal;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.dto.response.AccessView;

/** Typed User result; denied decisions have no routing grant. */
public record AccessDecision(boolean allowed, int status, @Nullable AccessView access) {
}
