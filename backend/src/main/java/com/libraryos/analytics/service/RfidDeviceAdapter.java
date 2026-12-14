package com.libraryos.analytics.service;

import java.util.Optional;

public interface RfidDeviceAdapter {
    boolean isConnected();
    Optional<String> readTagAccession();
}
