// Once a second, tells the app what the YouTube player is doing.
let last = null;
let started = false;
let qualitySet = false;

// YouTube's mobile page waits for a tap before playing; start it ourselves.
function startPlayback(video, player) {
  if (started) return;
  if (!video.paused) {
    started = true;
    return;
  }
  try {
    player.wrappedJSObject.playVideo();
  } catch (e) {
    video.play().catch(() => {});
  }
}

function report() {
  const video = document.querySelector("video");
  const player = document.querySelector("#movie_player");
  const message = { url: location.href, hasVideo: !!video };

  if (video) {
    const now = { at: performance.now(), time: video.currentTime };
    // A forward jump much larger than the elapsed time is a skip.
    if (last && !video.paused) {
      const jump = now.time - last.time - ((now.at - last.at) / 1000) * video.playbackRate;
      if (jump > 3) message.skipped = { from: last.time, to: now.time };
    }
    last = now;

    const quality = video.getVideoPlaybackQuality();
    message.time = video.currentTime;
    message.duration = video.duration || 0;
    message.paused = video.paused;
    message.muted = video.muted;
    message.width = video.videoWidth;
    message.height = video.videoHeight;
    message.dropped = quality.droppedVideoFrames;
    message.frames = quality.totalVideoFrames;
    message.error = video.error ? video.error.code : 0;
  }
  if (video && player) startPlayback(video, player);
  if (player) {
    message.adShowing = player.classList.contains("ad-showing");
    message.codecs = document.documentElement.dataset.leenFormat || "no MediaSource";
    try {
      const page = player.wrappedJSObject;
      const wanted = document.documentElement.dataset.leenQuality;
      if (wanted && started && !qualitySet) {
        page.setPlaybackQualityRange(wanted, wanted);
        qualitySet = true;
      }
      message.quality = String(page.getPlaybackQuality());
      message.qualities = String(page.getAvailableQualityLevels());
    } catch (e) {
      message.quality = String(e);
    }
  }
  const problem = document.querySelector(
    ".ytp-error-content, ytm-player-error-message-renderer, ytd-enforcement-message-view-model, .playability-status-message"
  );
  if (problem) message.problem = problem.textContent.trim().slice(0, 200);

  browser.runtime.sendNativeMessage("leen", message).catch(() => {});
}

if (window === window.top) setInterval(report, 1000);
