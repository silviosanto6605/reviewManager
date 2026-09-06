package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.service.AlbumService;
import com.silviosanto.reviewManager.service.CsvService;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

@RestController
@RequestMapping("/api/albums")
public class AlbumController {
    private final AlbumService albumService;
    private final CsvService csvService;

    public AlbumController(AlbumService service, CsvService csvService) {
        this.albumService = service;
        this.csvService = csvService;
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

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<AlbumResponseDto> importCsv(@RequestParam("file") MultipartFile file) {
        List<AlbumRequestDto> dtos = csvService.parseCsv(file);
        return albumService.saveAlbumsBatch(dtos);
    }

    @GetMapping(value = "/export/csv", produces = "text/csv")
    public ResponseEntity<Resource> exportCsv() {
        List<AlbumResponseDto> albums = albumService.getAllAlbumsList();
        ByteArrayInputStream stream = csvService.writeCsv(albums);
        InputStreamResource resource = new InputStreamResource(stream);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=albums.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(resource);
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
