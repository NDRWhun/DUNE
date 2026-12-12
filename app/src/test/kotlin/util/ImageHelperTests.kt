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

	test("ImageHelper.getCardImageSize() is the card's size in pixels at normal quality") {
		// A 100x150 dp poster card and a 184x104 dp thumbnail card on a 1080p TV (density 2)
		ImageHelper.getCardImageSize(100, 2f, 1f) shouldBe 200
		ImageHelper.getCardImageSize(150, 2f, 1f) shouldBe 300
		ImageHelper.getCardImageSize(184, 2f, 1f) shouldBe 368
		ImageHelper.getCardImageSize(104, 2f, 1f) shouldBe 208

		// Rounded the same way as the card's own size, on a 720p TV (density 1.33125)
		ImageHelper.getCardImageSize(150, 1.33125f, 1f) shouldBe Math.round(150 * 1.33125f)
		ImageHelper.getCardImageSize(133, 1.33125f, 1f) shouldBe Math.round(133 * 1.33125f)
	}

	test("ImageHelper.getCardImageSize() applies the image quality") {
		ImageHelper.getCardImageSize(150, 2f, ImageHelper.getQualityMultiplier("low")) shouldBe 225
		ImageHelper.getCardImageSize(150, 2f, ImageHelper.getQualityMultiplier("normal")) shouldBe 300
		ImageHelper.getCardImageSize(150, 2f, ImageHelper.getQualityMultiplier("high")) shouldBe 450
	}

	test("ImageHelper.getCardImageSize() never returns less than one pixel") {
		ImageHelper.getCardImageSize(0, 2f, 1f) shouldBe 1
	}
})
