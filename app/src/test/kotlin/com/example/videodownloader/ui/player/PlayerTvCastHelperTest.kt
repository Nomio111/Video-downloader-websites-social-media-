package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerTvCastHelperTest {

  @Test
  fun parseByteRange_handlesOpenEndedClosedAndSuffixRanges() {
    assertEquals(ByteRange(0L, 999L), TvCastProtocolHelper.parseByteRange("bytes=0-", 1000L))
    assertEquals(ByteRange(100L, 199L), TvCastProtocolHelper.parseByteRange("bytes=100-199", 1000L))
    assertEquals(ByteRange(900L, 999L), TvCastProtocolHelper.parseByteRange("bytes=-100", 1000L))
    assertEquals(ByteRange(500L, 999L), TvCastProtocolHelper.parseByteRange("bytes=500-5000", 1000L))
    assertNull(TvCastProtocolHelper.parseByteRange("bytes=1000-1200", 1000L))
    assertNull(TvCastProtocolHelper.parseByteRange("items=0-10", 1000L))
  }

  @Test
  fun parseSsdpHeaders_extractsLocationAndUsn() {
    val ssdp =
      "HTTP/1.1 200 OK\r\n" +
        "LOCATION: http://192.168.1.42:1400/xml/device_description.xml\r\n" +
        "USN: uuid:1234::urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
    assertEquals(
      "http://192.168.1.42:1400/xml/device_description.xml",
      TvCastProtocolHelper.parseLocationFromSsdpResponse(ssdp),
    )
    assertEquals(
      "uuid:1234::urn:schemas-upnp-org:device:MediaRenderer:1",
      TvCastProtocolHelper.parseUsnFromSsdpResponse(ssdp),
    )
  }

  @Test
  fun parseDeviceDescription_resolvesAvTransportControlUrl() {
    val xml =
      """
      <root>
        <device>
          <friendlyName>Living Room &amp; LG TV</friendlyName>
          <modelName>OLED55</modelName>
          <serviceList>
            <service>
              <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
              <controlURL>/ctrl/rc</controlURL>
            </service>
            <service>
              <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
              <controlURL>/ctrl/avt</controlURL>
            </service>
          </serviceList>
        </device>
      </root>
      """.trimIndent()
    val device =
      TvCastProtocolHelper.parseDeviceDescription(
        xml = xml,
        locationUrl = "http://192.168.1.50:8080/desc.xml",
        fallbackUsn = "uuid:tv",
      )
    assertNotNull(device)
    assertEquals("Living Room & LG TV", device!!.friendlyName)
    assertEquals("OLED55", device.modelName)
    assertEquals("http://192.168.1.50:8080/ctrl/avt", device.controlUrl)
    assertEquals("192.168.1.50", device.hostAddress)
  }

  @Test
  fun formatDlnaTimeAndSoapEnvelope_escapeXmlSafely() {
    assertEquals("01:02:05", TvCastProtocolHelper.formatDlnaTime(3_725_900L))
    val soap =
      TvCastProtocolHelper.buildSetAvTransportUriSoap(
        serviceType = TvCastProtocolHelper.DEFAULT_AV_TRANSPORT_SERVICE,
        mediaUrl = "http://192.168.1.10:8080/media/tok/a&b.mp4",
        title = "Film <4K> & More",
        mimeType = "video/mp4",
        isAudio = false,
      )
    assertTrue(soap.contains("SetAVTransportURI"))
    assertTrue(soap.contains("<CurrentURI>http://192.168.1.10:8080/media/tok/a&amp;b.mp4</CurrentURI>"))
    // DIDL-Lite metadata is XML-escaped inside CurrentURIMetaData per UPnP SOAP spec.
    val didl =
      TvCastProtocolHelper.buildDidlLiteMetadata(
        title = "Film <4K> & More",
        mediaUrl = "http://192.168.1.10:8080/media/tok/a&b.mp4",
        mimeType = "video/mp4",
        isAudio = false,
      )
    assertTrue(didl.contains("<dc:title>Film &lt;4K&gt; &amp; More</dc:title>"))
    assertTrue(soap.contains("Film &amp;lt;4K&amp;gt; &amp;amp; More"))
  }
}
