package io.github.xororz.localdream.utils.image

internal fun alignAlphaRows(
    alphaBytes: ByteArray,
    sourceWidth: Int,
    sourceHeight: Int,
    targetRowBytes: Int,
): ByteArray {
    if (targetRowBytes == sourceWidth) return alphaBytes
    return ByteArray(targetRowBytes * sourceHeight).also { padded ->
        repeat(sourceHeight) { row ->
            alphaBytes.copyInto(
                destination = padded,
                destinationOffset = row * targetRowBytes,
                startIndex = row * sourceWidth,
                endIndex = (row + 1) * sourceWidth,
            )
        }
    }
}
