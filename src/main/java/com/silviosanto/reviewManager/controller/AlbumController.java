package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.service.AlbumService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/albums")
public class AlbumController {
    private final AlbumService albumService;

    public AlbumController(AlbumService service) {
        this.albumService = service;
    }

    @GetMapping
    public Page<AlbumResponseDto> getAllAlbums(
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) Double minMark,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 15, sort = "listenDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return albumService.getAllAlbums(genre, minMark, search, pageable);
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
