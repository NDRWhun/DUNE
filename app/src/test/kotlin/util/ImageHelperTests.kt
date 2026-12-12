package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ImageHelperTests : FunSpec({
	test("ImageHelper.getQualityMultiplier() maps the image quality setting") {
		ImageHelper.getQualityMultiplier("low") shouldBe 0.75f
		ImageHelper.getQualityMultiplier("normal") shouldBe 1f
		ImageHelper.getQualityMultiplier("high") shouldBe 1.5f
		ImageHelper.getQualityMultiplier("unknown") shouldBe 1f
	}

	test("ImageHelper.getCardImageSize() is the shown size in pixels at normal quality") {
		// A 100x150 dp poster card and a 200x110 dp Continue watching card on a 1080p TV (density 2)
		ImageHelper.getCardImageSize(200, 1f) shouldBe 200
		ImageHelper.getCardImageSize(300, 1f) shouldBe 300
		ImageHelper.getCardImageSize(400, 1f) shouldBe 400
		ImageHelper.getCardImageSize(220, 1f) shouldBe 220
	}

	test("ImageHelper.getCardImageSize() applies the image quality") {
		ImageHelper.getCardImageSize(300, ImageHelper.getQualityMultiplier("low")) shouldBe 225
		ImageHelper.getCardImageSize(300, ImageHelper.getQualityMultiplier("normal")) shouldBe 300
		ImageHelper.getCardImageSize(300, ImageHelper.getQualityMultiplier("high")) shouldBe 450

		// Rounded to the nearest pixel: 0.75 x 133 = 99.75 and 1.5 x 133 = 199.5
		ImageHelper.getCardImageSize(133, ImageHelper.getQualityMultiplier("low")) shouldBe 100
		ImageHelper.getCardImageSize(133, ImageHelper.getQualityMultiplier("high")) shouldBe 200
	}

	test("ImageHelper.getCardImageSize() never returns less than one pixel") {
		ImageHelper.getCardImageSize(0, 1f) shouldBe 1
		ImageHelper.getCardImageSize(1, ImageHelper.getQualityMultiplier("low")) shouldBe 1
	}
})
