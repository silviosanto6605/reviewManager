package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AlbumService {

    private final AlbumRepository albumRepository;
    private final GenreRepository genreRepository;


    public AlbumService(AlbumRepository albumRepository, GenreRepository genreRepository) {
        this.albumRepository = albumRepository;
        this.genreRepository = genreRepository;
    }
    
    public List<AlbumResponseDto> getAllAlbums(){
        return albumRepository.findAll()
                .stream()
                .map(AlbumResponseDto::fromEntity)
                .toList();
    }

    public AlbumResponseDto getAlbumById(Long id){
        return albumRepository.findById(id)
                .map(AlbumResponseDto::fromEntity)
                .orElseThrow(()-> new ResourceNotFoundException("Album non trovato con id: "+id));
    }

    public void deleteAlbum(Long id) {
        if (!albumRepository.existsById(id)) {
            throw new ResourceNotFoundException("Impossibile eliminare: album non trovato con id: " + id);
        }
        albumRepository.deleteById(id);
    }

    public AlbumResponseDto saveAlbumFromDto(@Valid AlbumRequestDto dto) {

        if (dto == null) {
            throw new IllegalArgumentException("DTO cannot be null");
        }

        Genre genre = null;
        if (dto.genreName() != null && !dto.genreName().isBlank()) {
            genre = genreRepository.findByNameIgnoreCase(dto.genreName().trim())
                    .orElseGet(() -> {
                        Genre newGenre = new Genre();
                        newGenre.setName(dto.genreName().trim());
                        return genreRepository.save(newGenre);
                    });
        }

        Album album = dto.toEntity(genre);
        Album savedAlbum = albumRepository.save(album);
        return AlbumResponseDto.fromEntity(savedAlbum);
    }
}
