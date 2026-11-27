package dev.namdev.carmedia

import dev.namdev.carmedia.core.BrowseTree
import dev.namdev.carmedia.core.InMemoryResumptionStore
import dev.namdev.carmedia.core.Resumption
import dev.namdev.carmedia.core.SampleCatalog
import dev.namdev.carmedia.library.CarLibrary
import dev.namdev.carmedia.library.MediaItemFactory

const val ARTWORK_AUTHORITY = "dev.namdev.carmedia.artwork"

fun testLibrary(resumption: Resumption? = null) = CarLibrary(
    BrowseTree(SampleCatalog.catalog),
    InMemoryResumptionStore(resumption),
    MediaItemFactory(ARTWORK_AUTHORITY),
)
