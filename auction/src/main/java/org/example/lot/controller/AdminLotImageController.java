package org.example.lot.controller;


import lombok.RequiredArgsConstructor;
import org.example.lot.services.LotImageService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/admin/lots/{lotId}/images")
@RequiredArgsConstructor
public class AdminLotImageController {

	private final LotImageService lotImageService;

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public Flux<String> uploadImages(
			@PathVariable String lotId,
			@RequestPart("files") Flux<FilePart> files) {
		return lotImageService.upload(lotId, files);
	}
}
