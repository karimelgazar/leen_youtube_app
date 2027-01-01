"use strict";
// Connects a YouTube page to the app: applies the parent's settings, hides
// Shorts, and in child mode strips the page down to the picture.

const root = document.documentElement;
let config = { mode: "parent", hideShorts: true, quality: "auto" };
let started = false;
let pausedByApp = false;
let qualityFor = null;

// Hidden until the app says otherwise, so Shorts never flash on screen.
root.classList.add("leen-hide-shorts");

const port = browser.runtime.connectNative("leen");

port.onMessage.addListener((message) => {
  const video = document.querySelector("video");
  switch (message.type) {
    case "config":
      config = message;
      qualityFor = null;
      root.classList.toggle("leen-hide-shorts", config.hideShorts);
      root.classList.toggle("leen-child", config.mode === "child");
      root.classList.toggle("leen-fill", config.fill);
      tidyShorts();
      break;
    case "play":
      pausedByApp = false;
      player("playVideo");
      break;
    case "pause":
      pausedByApp = true;
      player("pauseVideo");
      video?.pause();
      break;
    case "seek":
      player("seekTo", message.to, true);
      break;
  }
});

// Calls YouTube's own player object, which lives in the page's world.
function player(name, ...args) {
  try {
    const page = document.getElementById("movie_player")?.wrappedJSObject;
    return typeof page?.[name] === "function" ? page[name](...args) : undefined;
  } catch (e) {
    return undefined;
  }
}

function isSignedIn() {
  try {
    const value = window.wrappedJSObject.ytcfg?.get("LOGGED_IN");
    return typeof value === "boolean" ? value : null;
  } catch (e) {
    return null;
  }
}

// Tabs and filter buttons have no Shorts link, only the word.
function tidyShorts() {
  if (!config.hideShorts) return;
  if (location.pathname.startsWith("/shorts")) {
    location.replace("/");
    return;
  }
  const labels = document.querySelectorAll(
    "yt-tab-shape, [role=tab], ytm-chip-cloud-chip-renderer, chip-view-model, yt-chip-cloud-chip-renderer, ytm-pivot-bar-item-renderer"
  );
  for (const label of labels) {
    label.classList.toggle("leen-shorts", label.textContent.trim().toLowerCase() === "shorts");
  }
}

const PROBLEM =
  "ytm-player-error-message-renderer, .playability-status-message, .ytp-error-content, ytm-enforcement-message-view-model";

function tick() {
  tidyShorts();
  const video = document.querySelector("#movie_player video, video");
  const element = document.getElementById("movie_player");
  const videoId = String(player("getVideoData")?.video_id ?? "");

  if (video && !video.paused) started = true;
  if (config.mode === "child" && video && !started && !pausedByApp) player("playVideo");
  if (started && videoId && qualityFor !== videoId) {
    qualityFor = videoId;
    if (config.quality !== "auto") player("setPlaybackQualityRange", config.quality, config.quality);
  }

  const duration = video && Number.isFinite(video.duration) ? video.duration : 0;
  const time = video?.currentTime ?? 0;
  port.postMessage({
    path: location.pathname,
    videoId,
    time,
    duration,
    paused: video?.paused ?? true,
    ended: !!video && started && (video.ended || (video.paused && duration > 0 && time >= duration - 0.3)),
    buffering: !!video && !video.paused && video.readyState < 3,
    ad: element?.classList.contains("ad-showing") ?? false,
    height: video?.videoHeight ?? 0,
    signedIn: isSignedIn(),
    problem: document.querySelector(PROBLEM)?.textContent.trim().slice(0, 200) ?? "",
  });
}

const timer = setInterval(tick, 500);
port.onDisconnect.addListener(() => clearInterval(timer));
