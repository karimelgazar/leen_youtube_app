// Runs in the page before YouTube's own code.

// Note which video format the player really uses, for probe.js to report.
(() => {
  // YouTube rewrites the address later, so keep the requested quality now.
  const quality = new URLSearchParams(location.search).get("leen_quality");
  if (quality) document.documentElement.dataset.leenQuality = quality;

  const addSourceBuffer = MediaSource.prototype.addSourceBuffer;
  const note = (type) => {
    if (/^video/.test(type)) document.documentElement.dataset.leenFormat = type;
  };
  MediaSource.prototype.addSourceBuffer = function (type) {
    note(type);
    return addSourceBuffer.call(this, type);
  };
  const changeType = SourceBuffer.prototype.changeType;
  SourceBuffer.prototype.changeType = function (type) {
    note(type);
    return changeType.call(this, type);
  };
})();

// When the page is opened with leen_h264=1, tell YouTube that VP9, VP8 and AV1 are unsupported so it sends
// H.264, which nearly every tablet decodes in hardware.
(() => {
  if (!new URLSearchParams(location.search).has("leen_h264")) return;
  const blocked = (type) => /vp0?[89]|av01|av1/i.test(String(type));

  const isTypeSupported = MediaSource.isTypeSupported.bind(MediaSource);
  MediaSource.isTypeSupported = (type) => !blocked(type) && isTypeSupported(type);

  const canPlayType = HTMLMediaElement.prototype.canPlayType;
  HTMLMediaElement.prototype.canPlayType = function (type) {
    return blocked(type) ? "" : canPlayType.call(this, type);
  };

  const capabilities = navigator.mediaCapabilities;
  if (capabilities) {
    const decodingInfo = capabilities.decodingInfo.bind(capabilities);
    capabilities.decodingInfo = (config) =>
      blocked(config?.video?.contentType)
        ? Promise.resolve({ supported: false, smooth: false, powerEfficient: false })
        : decodingInfo(config);
  }
})();
