package com.gulfshore.pms.dto.response;

import java.time.Instant;

/** Tells the sign-in pages and the banner whether this is the public demo, and when its data is reset. */
public record DemoInfoResponse(boolean demo, Instant nextResetAt) {
}
