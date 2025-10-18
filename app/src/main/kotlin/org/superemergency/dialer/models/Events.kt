package org.superemergency.dialer.models

sealed class Events {
    data object RefreshCallLog : Events()
}
