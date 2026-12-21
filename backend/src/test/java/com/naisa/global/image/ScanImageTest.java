package com.naisa.global.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

class ScanImageTest {

	private static final ScanImage.Errors ERRORS = new ScanImage.Errors(ErrorCode.FURNITURE_SCAN_INVALID_IMAGE,
		ErrorCode.FURNITURE_SCAN_TOO_LARGE);

	private static ScanImage normalize(byte[] content) {
		return ScanImage.normalize(content, 512, ERRORS);
	}

	@Test
	void usesTheGivenLongSide() throws IOException {
		ScanImage image = ScanImage.normalize(png(4000, 3000, BufferedImage.TYPE_INT_RGB), 1024, ERRORS);
		assertThat(image.width()).isEqualTo(1024);
		assertThat(image.height()).isEqualTo(768);
	}

	@Test
	void shrinksTheLongSideTo512AndKeepsTheShape() throws IOException {
		ScanImage image = normalize(png(4000, 3000, BufferedImage.TYPE_INT_RGB));

		BufferedImage result = ImageIO.read(new ByteArrayInputStream(image.jpeg()));
		assertThat(result.getWidth()).isEqualTo(512);
		assertThat(result.getHeight()).isEqualTo(384);
		assertThat(image.width()).isEqualTo(512);
		// JPEG로 다시 만들었다.
		assertThat(image.jpeg()[0]).isEqualTo((byte) 0xFF);
		assertThat(image.jpeg()[1]).isEqualTo((byte) 0xD8);
	}

	@Test
	void smallPhotosAreNotEnlarged() throws IOException {
		ScanImage image = normalize(png(300, 200, BufferedImage.TYPE_INT_RGB));
		assertThat(image.width()).isEqualTo(300);
		assertThat(image.height()).isEqualTo(200);
	}

	@Test
	void removesExifSuchAsGpsLocation() throws IOException {
		byte[] withExif = insertExif(jpeg(800, 600), "GPS 37.5665N 126.9780E");
		assertThat(contains(withExif, "Exif")).isTrue();

		byte[] cleaned = normalize(withExif).jpeg();

		assertThat(contains(cleaned, "Exif")).isFalse();
		assertThat(contains(cleaned, "GPS")).isFalse();
		// 메타데이터만 다른 같은 사진은 같은 해시가 돼 결과를 재사용한다.
		assertThat(normalize(withExif).sha256()).isEqualTo(normalize(jpeg(800, 600)).sha256());
	}

	@Test
	void transparentAreasBecomeWhiteInsteadOfBlack() throws IOException {
		ScanImage image = normalize(png(100, 100, BufferedImage.TYPE_INT_ARGB));
		int corner = ImageIO.read(new ByteArrayInputStream(image.jpeg())).getRGB(0, 0) & 0xFFFFFF;
		assertThat(corner).isGreaterThan(0xF0F0F0);
	}

	@Test
	void samePhotoGivesTheSameHashSoTheResultCanBeReused() throws IOException {
		byte[] photo = png(1000, 800, BufferedImage.TYPE_INT_RGB);
		assertThat(normalize(photo).sha256()).isEqualTo(normalize(photo).sha256());
		assertThat(normalize(photo).sha256()).hasSize(32);
	}

	@Test
	void rejectsHugeImagesBeforeDecodingThem() throws IOException {
		// 머리말만 6만×1만 픽셀로 고친 작은 PNG: 풀면 6억 화소다.
		byte[] bomb = withPngSize(png(10, 10, BufferedImage.TYPE_INT_RGB), 60_000, 10_000);
		assertThatThrownBy(() -> normalize(bomb))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("5,000만 화소");
	}

	@Test
	void rejectsFilesThatAreNotPhotos() {
		assertThatThrownBy(() -> normalize(new byte[0])).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> normalize("GIF89a....".getBytes(StandardCharsets.US_ASCII)))
			.isInstanceOf(BusinessException.class)
			.extracting(exception -> ((BusinessException) exception).getErrorCode())
			.isEqualTo(ErrorCode.FURNITURE_SCAN_INVALID_IMAGE);
		byte[] truncated = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01};
		assertThatThrownBy(() -> normalize(truncated)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> normalize(new byte[ScanImage.MAX_BYTES + 1]))
			.extracting(exception -> ((BusinessException) exception).getErrorCode())
			.isEqualTo(ErrorCode.FURNITURE_SCAN_TOO_LARGE);
	}

	private static byte[] png(int width, int height, int type) throws IOException {
		BufferedImage image = new BufferedImage(width, height, type);
		for (int x = 0; x < width; x += 3) image.setRGB(x, height / 2, 0xFF336699);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private static byte[] jpeg(int width, int height) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", output);
		return output.toByteArray();
	}

	/** SOI 바로 뒤에 APP1(Exif) 조각을 넣는다. 휴대폰 사진이 위치·기기 정보를 담는 자리다. */
	private static byte[] insertExif(byte[] jpeg, String payload) {
		byte[] body = ("Exif\0\0" + payload).getBytes(StandardCharsets.US_ASCII);
		ByteBuffer buffer = ByteBuffer.allocate(jpeg.length + 4 + body.length);
		buffer.put(jpeg, 0, 2);
		buffer.put((byte) 0xFF).put((byte) 0xE1).putShort((short) (body.length + 2)).put(body);
		buffer.put(jpeg, 2, jpeg.length - 2);
		return buffer.array();
	}

	/** PNG IHDR의 가로·세로를 바꾸고 CRC를 다시 계산한다. */
	private static byte[] withPngSize(byte[] png, int width, int height) {
		byte[] copy = png.clone();
		ByteBuffer buffer = ByteBuffer.wrap(copy);
		buffer.putInt(16, width).putInt(20, height);
		CRC32 crc = new CRC32();
		crc.update(copy, 12, 17);
		buffer.putInt(29, (int) crc.getValue());
		return copy;
	}

	private static boolean contains(byte[] content, String text) {
		return new String(content, StandardCharsets.ISO_8859_1).contains(text);
	}
}
