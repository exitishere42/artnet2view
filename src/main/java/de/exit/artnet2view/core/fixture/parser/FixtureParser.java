package de.exit.artnet2view.core.fixture.parser;

import de.exit.artnet2view.core.fixture.FixtureDefinition;

import java.io.InputStream;

/**
 * Universal interface for lighting fixture profile parsers (QXF, GDTF).
 */
public interface FixtureParser {

    /**
     * Checks if this parser supports the given file format.
     *
     * @param fileName File name (e.g. "device.qxf" or "fixture.gdtf")
     * @return true if supported
     */
    boolean supports(String fileName);

    /**
     * Parses a fixture profile from an input stream.
     *
     * @param inputStream      Input data stream
     * @param sourceIdentifier File name or identifier for fallback naming
     * @return Parsed {@link FixtureDefinition}
     * @throws Exception on parsing errors
     */
    FixtureDefinition parse(InputStream inputStream, String sourceIdentifier) throws Exception;
}
