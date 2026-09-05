package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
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
        return albumService.getAllAlbums();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AlbumResponseDto createAlbum(@Valid @RequestBody AlbumRequestDto albumRequestDto){
        return albumService.saveAlbumFromDto(albumRequestDto);
    }


    @GetMapping("/{id}")
    public AlbumResponseDto getAlbumById(@PathVariable Long id){
        return albumService.getAlbumById(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAlbum(@PathVariable Long id){
        albumService.deleteAlbum(id);
    }

    @PutMapping("/{id}")
    public AlbumResponseDto updateAlbum(@PathVariable Long id, @Valid @RequestBody AlbumRequestDto albumRequestDto) {
        return albumService.updateAlbum(id, albumRequestDto);
    }

}
