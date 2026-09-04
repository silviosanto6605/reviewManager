package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.service.AlbumService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/albums")
public class AlbumController {
    private final AlbumService albumService;

    public AlbumController(AlbumService service) {
        this.albumService = service;
    }

    @GetMapping
    public List<AlbumResponseDto> getAllAlbums(){
        return albumService
                .getAllAlbums()
                .stream()
                .map(AlbumResponseDto::fromEntity)
                .toList();

    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AlbumResponseDto createAlbum(@Valid @RequestBody AlbumRequestDto albumRequestDto){
        Album savedAlbum = albumService.saveAlbumFromDto(albumRequestDto);
        return AlbumResponseDto.fromEntity(savedAlbum);
    }

}
