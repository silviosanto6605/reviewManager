package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.ListenedRequestDto;
import com.silviosanto.reviewManager.dto.ListeningAlbumDto;
import com.silviosanto.reviewManager.dto.MatchRequestDto;
import com.silviosanto.reviewManager.dto.SyncResultDto;
import com.silviosanto.reviewManager.service.ListeningService;
import com.silviosanto.reviewManager.service.SpotifySyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/listening")
@Tag(name = "Listening", description = "Album salvati su Spotify, da ascoltare o recensire")
public class ListeningController {

    private final ListeningService listeningService;
    private final SpotifySyncService syncService;

    public ListeningController(ListeningService listeningService, SpotifySyncService syncService) {
        this.listeningService = listeningService;
        this.syncService = syncService;
    }

    @GetMapping
    @Operation(summary = "Elenco degli album salvati con categoria e abbinamento")
    public List<ListeningAlbumDto> getAll() {
        return listeningService.getAll();
    }

    @PostMapping("/sync")
    @Operation(summary = "Aggiorna gli album da Spotify e gli ascolti da stats.fm")
    public SyncResultDto sync() {
        return syncService.sync();
    }

    @PutMapping("/{id}/match")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Conferma una recensione, o nessuna se albumId è nullo")
    public void decideMatch(@PathVariable Long id, @RequestBody MatchRequestDto request) {
        listeningService.decideMatch(id, request.albumId());
    }

    @PutMapping("/{id}/listened")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Segna come ascoltato o mai sentito; nullo torna agli ascolti di stats.fm")
    public void setListened(@PathVariable Long id, @RequestBody ListenedRequestDto request) {
        listeningService.setListened(id, request.listened());
    }

    @PutMapping("/{id}/separate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mostra le edizioni come dischi diversi")
    public void separateEditions(@PathVariable Long id) {
        listeningService.setSeparate(id, true);
    }

    @DeleteMapping("/{id}/separate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Riunisce le edizioni dello stesso disco")
    public void joinEditions(@PathVariable Long id) {
        listeningService.setSeparate(id, false);
    }

    @DeleteMapping("/{id}/match")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Annulla la scelta fatta su un abbinamento")
    public void clearDecision(@PathVariable Long id) {
        listeningService.clearDecision(id);
    }
}
