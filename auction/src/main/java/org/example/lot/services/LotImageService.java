
package org.example.lot.services;

import lombok.RequiredArgsConstructor;
import org.example.exeption.LotNotFoundException;
import org.example.lot.model.Lot;
import org.example.lot.model.LotRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
public class LotImageService {

	private final S3Client s3Client;
	private final LotRepository lotRepository;

	@Value("${supabase.bucket}")
	private String bucket;

	@Value("${supabase.public-base-url}")
	private String publicBaseUrl;

	public String getImageUrl(String key) {
		if (key == null || key.isBlank()) {
			return null;
		}

		return publicBaseUrl.replaceAll("/+$", "")
				+ "/" + key;
	}

	public Flux<String> upload(String lotId, Flux<FilePart> files) {

		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(
						new LotNotFoundException(lotId)
				))
				.flatMapMany(lot -> {

					int startIndex = lot.getImageUrls() != null
							? lot.getImageUrls().size()
							: 0;

					AtomicInteger counter =
							new AtomicInteger(startIndex + 1);

					return files
							.flatMap(file ->
									saveFileToS3(
											lotId,
											file,
											counter.getAndIncrement()
									)
							)
							.collectList()
							.flatMapMany(newKeys -> {

								List<String> allKeys = new ArrayList<>();

								if (lot.getImageUrls() != null) {
									allKeys.addAll(lot.getImageUrls());
								}

								allKeys.addAll(newKeys);

								lot.setImageUrls(allKeys);

								return lotRepository.save(lot)
										.thenMany(Flux.fromIterable(newKeys));
							});
				});
	}

	private Mono<String> saveFileToS3(
			String lotId,
			FilePart file,
			int fileIndex
	) {

		String extension = getExtension(file.filename());
		String key = "lots/" + lotId + "/" + fileIndex + extension;

		return Mono.usingWhen(

				Mono.fromCallable(() ->
								Files.createTempFile("upload-", ".tmp")
						)
						.subscribeOn(Schedulers.boundedElastic()),

				tempFile -> file.transferTo(tempFile)
						.then(Mono.fromCallable(() -> {

							PutObjectRequest putRequest =
									PutObjectRequest.builder()
											.bucket(bucket)
											.key(key)
											.contentType(
													file.headers().getContentType() != null
															? file.headers()
															.getContentType()
															.toString()
															: "application/octet-stream"
											)
											.build();

							s3Client.putObject(
									putRequest,
									RequestBody.fromFile(tempFile)
							);

							return key;

						}).subscribeOn(Schedulers.boundedElastic())),

				tempFile -> Mono.fromCallable(() ->
								Files.deleteIfExists(tempFile)
						)
						.subscribeOn(Schedulers.boundedElastic())
						.then()
		);
	}

	/**
	 * Удаляет все изображения конкретного лота из Filebase.
	 */
	public Mono<Void> deleteImages(String lotId) {

		return Mono.fromRunnable(() -> {

			ListObjectsV2Request listRequest =
					ListObjectsV2Request.builder()
							.bucket(bucket)
							.prefix("lots/" + lotId + "/")
							.build();

			s3Client.listObjectsV2(listRequest)
					.contents()
					.forEach(object -> {

						s3Client.deleteObject(
								DeleteObjectRequest.builder()
										.bucket(bucket)
										.key(object.key())
										.build()
						);

					});

		}).subscribeOn(Schedulers.boundedElastic()).then();
	}

	private String getExtension(String filename) {

		if (filename == null || filename.isBlank()) {
			return ".jpg";
		}

		int dot = filename.lastIndexOf('.');

		if (dot > 0 && dot < filename.length() - 1) {

			String extension =
					filename.substring(dot).toLowerCase();

			if (extension.matches("\\.(jpg|jpeg|png|gif|webp)$")) {
				return extension;
			}
		}

		return ".jpg";
	}
}
