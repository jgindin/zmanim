/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location

import com.gindin.zmanim.android.location.acquirers.LocationAcquirer

/** Supplies the acquirer for each way of finding the location. */
fun interface LocationAcquirers {

  fun forType(type: AcquirerType): LocationAcquirer
}
