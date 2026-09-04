package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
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

    public Album saveAlbum(Album album){
        if(album == null)
            throw new IllegalArgumentException("Album cannot be null");

        if (album.getGenre() != null && album.getGenre().getId() == null){
            Genre savedGenre = genreRepository.save(album.getGenre());
            album.setGenre(savedGenre);
        }
        return albumRepository.save(album);
    }

    public List<Album> getAllAlbums(){
        return albumRepository.findAll();
    }


}
