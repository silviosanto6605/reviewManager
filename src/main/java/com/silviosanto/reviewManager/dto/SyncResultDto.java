package com.silviosanto.reviewManager.dto;

/** warning è valorizzato se il sync è riuscito solo in parte. */
public record SyncResultDto(int saved, int added, int removed, String warning) {
}
