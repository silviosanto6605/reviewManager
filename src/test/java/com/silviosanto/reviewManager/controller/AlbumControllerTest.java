package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.service.AlbumService;
import com.silviosanto.reviewManager.service.CsvService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@WebMvcTest(AlbumController.class)
class AlbumControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AlbumService albumService;

    @MockitoBean
    private CsvService csvService;

    @Test
    void testGetAllAlbumsWithQueryParamsReturnsPagedListAndStatusOk() throws Exception {
        AlbumResponseDto dto = new AlbumResponseDto(1L, "Souvlaki", "Slowdive", null, 9.0, null, "Shoegaze", "Vinyl");
        Page<AlbumResponseDto> mockPage = new PageImpl<>(List.of(dto), PageRequest.of(0, 15), 1);

        when(albumService.getAllAlbums(eq("Shoegaze"), eq(8.5), eq("Slowdive"), any(Pageable.class)))
                .thenReturn(mockPage);

        mockMvc.perform(get("/api/albums")
                        .param("genre", "Shoegaze")
                        .param("minMark", "8.5")
                        .param("search", "Slowdive")
                        .param("page", "0")
                        .param("size", "15")
                        .param("sort", "listenDate,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.size()").value(1))
                .andExpect(jsonPath("$.content[0].albumName").value("Souvlaki"))
                .andExpect(jsonPath("$.content[0].genreName").value("Shoegaze"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(albumService, times(1))
                .getAllAlbums(eq("Shoegaze"), eq(8.5), eq("Slowdive"), any(Pageable.class));
    }

    @Test
    void testCreateAlbumWithValidDataReturnsCreated() throws Exception {
        AlbumRequestDto requestDto = new AlbumRequestDto(
                "Souvlaki", "Slowdive", LocalDate.of(1993, 5, 17), 8.5, null, "Shoegaze", "Vinyl"
        );
        AlbumResponseDto responseDto = new AlbumResponseDto(
                1L, "Souvlaki", "Slowdive", LocalDate.of(1993, 5, 17), 8.5, null, "Shoegaze", "Vinyl"
        );

        when(albumService.saveAlbumFromDto(any(AlbumRequestDto.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.albumName").value("Souvlaki"))
                .andExpect(jsonPath("$.artistName").value("Slowdive"))
                .andExpect(jsonPath("$.genreName").value("Shoegaze"))
                .andExpect(jsonPath("$.ownedFormat").value("Vinyl"));

        verify(albumService, times(1)).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void testCreateAlbumWithMissingNamesReturnsBadRequest() throws Exception {
        AlbumRequestDto invalidDto = new AlbumRequestDto("", "", null, 8.0, null, null, null);

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDto)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void testCreateAlbumWithMarkAboveLimitReturnsBadRequest() throws Exception {
        AlbumRequestDto invalidDto = new AlbumRequestDto(
                "Ride the Lightning", "Metallica", null, 12.0, null, "Thrash Metal", "Vinyl"
        );

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDto)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void testCreateAlbumWhenInputInvalidReturnsCustomErrorResponse() throws Exception {
        AlbumRequestDto invalidAlbumDto = new AlbumRequestDto(null, null, null, null, null, null, null);

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidAlbumDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Errore di validazione dei dati"))
                .andExpect(jsonPath("$.errors.albumName").value("Il nome dell'album non può essere vuoto"))
                .andExpect(jsonPath("$.errors.artistName").value("Il nome dell'artista non può essere vuoto"));

        verify(albumService, never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void getAlbumByIdWhenExistsReturnOkAndDto() throws Exception {
        Long id = 1L;
        AlbumResponseDto responseDto = new AlbumResponseDto(
                id, "Dummy", "Portishead", null, 9.0, null, "Trip Hop", "CD"
        );

        when(albumService.getAlbumById(id)).thenReturn(responseDto);

        mockMvc.perform(get("/api/albums/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.albumName").value("Dummy"))
                .andExpect(jsonPath("$.artistName").value("Portishead"))
                .andExpect(jsonPath("$.ownedFormat").value("CD"));

        verify(albumService, times(1)).getAlbumById(id);
    }

    @Test
    void getAlbumByIdNotExistingThrowsResourceNotFoundExceptionAnd404() throws Exception {
        Long id = 999L;
        when(albumService.getAlbumById(id))
                .thenThrow(new ResourceNotFoundException("Album non trovato con id: " + id));

        mockMvc.perform(get("/api/albums/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Album non trovato con id: " + id));

        verify(albumService, times(1)).getAlbumById(id);
    }

    @Test
    void deleteAlbumWhenExistingReturnNoContent() throws Exception {
        Long id = 1L;
        doNothing().when(albumService).deleteAlbum(id);

        mockMvc.perform(delete("/api/albums/{id}", id))
                .andExpect(status().isNoContent());

        verify(albumService, times(1)).deleteAlbum(id);
    }

    @Test
    void deleteAlbumWhenNotFoundThrowsResourceNotFoundExceptionAndReturns404() throws Exception {
        Long id = 999L;
        doThrow(new ResourceNotFoundException("Impossibile eliminare: album non trovato con id: " + id))
                .when(albumService).deleteAlbum(id);

        mockMvc.perform(delete("/api/albums/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Impossibile eliminare: album non trovato con id: " + id));

        verify(albumService, times(1)).deleteAlbum(id);
    }

    @Test
    void updateAlbumValidDtoReturnsOkAndUpdatedDto() throws Exception {
        Long id = 1L;
        AlbumRequestDto updateDto = new AlbumRequestDto(
                "In Rainbows", "Radiohead", LocalDate.of(2007, 10, 10), 10.0, null, "Art Rock", "Vinyl"
        );
        AlbumResponseDto responseDto = new AlbumResponseDto(
                id, "In Rainbows", "Radiohead", LocalDate.of(2007, 10, 10), 10.0, null, "Art Rock", "Vinyl"
        );

        when(albumService.updateAlbum(eq(id), any(AlbumRequestDto.class)))
                .thenReturn(responseDto);

        mockMvc.perform(put("/api/albums/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.albumName").value("In Rainbows"))
                .andExpect(jsonPath("$.mark").value(10.0));

        verify(albumService, times(1)).updateAlbum(eq(id), any(AlbumRequestDto.class));
    }


    @Test
    void testUpdateAlbumWhenNotFoundReturnsExceptionAnd404() throws Exception {
        Long id = 999L;
        AlbumRequestDto updateDto = new AlbumRequestDto(
                "Dummy", "Portishead", null, 9.0, null, null, null
        );

        when(albumService.updateAlbum(eq(id), any(AlbumRequestDto.class)))
                .thenThrow(new ResourceNotFoundException("Album non trovato con id: " + id));


        mockMvc.perform(
                put("/api/albums/{id}",id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.message").value("Album non trovato con id: " + id));

        verify(albumService, times(1)).updateAlbum(eq(id), any(AlbumRequestDto.class));

    }

    @Test
    void testImportCsvReturnsCreatedAndList() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "albums.csv", "text/csv", "dummy content".getBytes(StandardCharsets.UTF_8)
        );
        AlbumRequestDto requestDto = new AlbumRequestDto("Souvlaki", "Slowdive", null, 9.0, null, "Shoegaze", "Vinyl");
        AlbumResponseDto responseDto = new AlbumResponseDto(1L, "Souvlaki", "Slowdive", null, 9.0, null, "Shoegaze", "Vinyl");

        when(csvService.parseCsv(any())).thenReturn(List.of(requestDto));
        when(albumService.saveAlbumsBatch(anyList())).thenReturn(List.of(responseDto));

        mockMvc.perform(multipart("/api/albums/import/csv").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].albumName").value("Souvlaki"));

        verify(csvService, times(1)).parseCsv(any());
        verify(albumService, times(1)).saveAlbumsBatch(anyList());
    }

    @Test
    void testExportCsvReturnsCsvFileAttachment() throws Exception {
        AlbumResponseDto responseDto = new AlbumResponseDto(1L, "Dummy", "Portishead", null, 9.0, null, "Trip Hop", "CD");
        String csvOutput = "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat\n1,Dummy,Portishead,,9.0,,Trip Hop,CD\n";
        ByteArrayInputStream inputStream = new ByteArrayInputStream(csvOutput.getBytes(StandardCharsets.UTF_8));

        when(albumService.getAllAlbumsList()).thenReturn(List.of(responseDto));
        when(csvService.writeCsv(anyList())).thenReturn(inputStream);

        mockMvc.perform(get("/api/albums/export/csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=albums.csv"))
                .andExpect(content().contentType("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("1,Dummy,Portishead,,9.0,,Trip Hop,CD")));

        verify(albumService, times(1)).getAllAlbumsList();
        verify(csvService, times(1)).writeCsv(anyList());
    }
}