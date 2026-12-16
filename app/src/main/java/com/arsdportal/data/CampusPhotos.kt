package com.arsdportal.data

/**
 * The campus pictures that ship inside the app, in the order they are shown.
 *
 * They are in the app rather than fetched, so a first install has something to look at with no
 * connection and nothing to download. Each one carries the caption written for it, because a
 * picture without words is not something this app shows: whoever uses the app gets the scene in
 * words, not the word "image". Channel posts appear above these once they are published.
 */
object CampusPhotos {

    data class CampusPhoto(val asset: String, val caption: String)

    /** The bundled pictures live in this folder inside the app's assets. */
    const val ASSET_DIR = "campus"

    val all: List<CampusPhoto> = listOf(
        CampusPhoto("01.jpg", "The herbal garden, with a green shade net over the beds and a board reading Herbal Garden in Hindi and English."),
        CampusPhoto("02.jpg", "The Commerce Department gate, with a blue sign in Hindi and English, an iron gate and charts on the wall beside it."),
        CampusPhoto("03.jpg", "A round green fountain on the lawn, dry, in front of a pink building."),
        CampusPhoto("04.jpg", "A plant nursery under green shade netting beside a building, with a hose lying on the ground."),
        CampusPhoto("05.jpg", "The college sports field and lawn, seen over the black fence, with tall trees along the far edge."),
        CampusPhoto("06.jpg", "The library entrance: a red brick building with a blue Library sign, a short flight of steps and wooden doors."),
        CampusPhoto("07.jpg", "A red building with palm trees in front, yellow barricades across the paved path and a student walking past."),
        CampusPhoto("08.jpg", "A covered courtyard with a glass roof and tiled floor, students standing together at the far end."),
        CampusPhoto("09.jpg", "A long red and cream classroom block along a paved walkway lined with trees, with two blue bins and students walking."),
        CampusPhoto("10.jpg", "A classroom block seen from above, with palm trees and two students walking on the path below."),
        CampusPhoto("11.jpg", "A green lawn with a covered walkway under the trees, and the flyover visible in the background."),
        CampusPhoto("12.jpg", "A red and cream building behind a low hedge and palm trees, with a paved path running to the right."),
        CampusPhoto("13.jpg", "The view from a classroom window: a tall palm tree, the lawn below, and a red building in the distance."),
        CampusPhoto("14.jpg", "Another view from a window: a palm tree in the foreground, the lawn, and the red building beyond."),
        CampusPhoto("15.jpg", "A large red and cream building with wide steps in front and two students walking on the paved ground."),
    )
}
