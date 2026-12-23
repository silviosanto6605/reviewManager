package com.silviosanto.reviewManager.dto;

/** albumId nullo significa "nessuna di queste recensioni". */
public record MatchRequestDto(Long albumId) {
}
