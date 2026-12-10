(() => {
  'use strict';

  const BASE_PX_PER_SEC = 56;
  const MIN_PX_PER_SEC = 18;
  const MAX_PX_PER_SEC = 224;
  const SUPPORTED_EXTENSIONS = ['.mp4', '.mov', '.webm'];

  const state = {
    clips: [],
    totalDuration: 0,
    currentTime: 0,
    isPlaying: false,
    selectedClipId: null,
    activeClipId: null,
    pxPerSecond: BASE_PX_PER_SEC,
    isScrubbingSeekBar: false,
    isUserScrollingTimeline: false,
    isProgrammaticScroll: false,
    pendingSeekTime: null,
    seekRafId: null,
    playbackRafId: null,
    scrollStopTimer: null,
    pinchStartDist: 0,
    pinchStartPxPerSec: BASE_PX_PER_SEC,
    isPinching: false,
    deferredInstallPrompt: null,
    nextClipSeq: 1
  };

  // DOM References
  const homeScreen = document.getElementById('home-screen');
  const editorScreen = document.getElementById('editor-screen');
  const newProjectBtn = document.getElementById('new-project-btn');
  const resumeProjectBtn = document.getElementById('resume-project-btn');
  const resumeProjectLabel = document.getElementById('resume-project-label');
  const installPwaBtn = document.getElementById('install-pwa-btn');
  const offlineBadge = document.getElementById('offline-badge');

  const backHomeBtn = document.getElementById('back-home-btn');
  const importVideosBtn = document.getElementById('import-videos-btn');
  const emptyImportBtn = document.getElementById('empty-import-btn');
  const timelineAddBtn = document.getElementById('timeline-add-btn');
  const fileInput = document.getElementById('video-file-input');
  const clipCountBadge = document.getElementById('clip-count-badge');

  const previewVideo = document.getElementById('preview-video');
  const preloadVideo = document.getElementById('preload-video');
  const previewEmpty = document.getElementById('preview-empty');
  const importLoader = document.getElementById('import-loader');
  const importLoaderText = document.getElementById('import-loader-text');

  const playPauseBtn = document.getElementById('play-pause-btn');
  const playIcon = document.getElementById('play-icon');
  const pauseIcon = document.getElementById('pause-icon');
  const currentTimeLabel = document.getElementById('current-time-label');
  const totalTimeLabel = document.getElementById('total-time-label');
  const seekBar = document.getElementById('seek-bar');

  const selectedClipPill = document.getElementById('selected-clip-pill');
  const selectedClipText = document.getElementById('selected-clip-text');
  const zoomOutBtn = document.getElementById('zoom-out-btn');
  const zoomInBtn = document.getElementById('zoom-in-btn');
  const zoomLevelLabel = document.getElementById('zoom-level-label');

  const timelineViewport = document.getElementById('timeline-viewport');
  const timelineScroll = document.getElementById('timeline-scroll');
  const timelineTrack = document.getElementById('timeline-track');
  const timelineRuler = document.getElementById('timeline-ruler');
  const spacerLeft = document.getElementById('spacer-left');
  const spacerRight = document.getElementById('spacer-right');
  const clipsContainer = document.getElementById('clips-container');
  const toastBanner = document.getElementById('toast-banner');

  let toastTimer = null;

  function showToast(message) {
    if (!toastBanner) return;
    toastBanner.textContent = message;
    toastBanner.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      toastBanner.classList.add('hidden');
    }, 2600);
  }

  function clamp(value, min, max) {
    return Math.min(Math.max(value, min), max);
  }

  function formatTime(seconds) {
    const safe = Number.isFinite(seconds) && seconds > 0 ? seconds : 0;
    const mins = Math.floor(safe / 60);
    const secs = Math.floor(safe % 60);
    const tenths = Math.floor((safe * 10) % 10);
    const mm = String(mins).padStart(2, '0');
    const ss = String(secs).padStart(2, '0');
    return `${mm}:${ss}.${tenths}`;
  }

  function formatRulerTime(seconds) {
    const mins = Math.floor(seconds / 60);
    const secs = Math.floor(seconds % 60);
    if (mins > 0) {
      return `${mins}:${String(secs).padStart(2, '0')}`;
    }
    return `${secs}s`;
  }

  function isSupportedVideoFile(file) {
    if (!file) return false;
    const type = (file.type || '').toLowerCase();
    const name = (file.name || '').toLowerCase();
    if (
      type === 'video/mp4' ||
      type === 'video/quicktime' ||
      type === 'video/webm' ||
      type.startsWith('video/')
    ) {
      return true;
    }
    return SUPPORTED_EXTENSIONS.some((ext) => name.endsWith(ext));
  }

  // =========================================================
  // SCREEN NAVIGATION
  // =========================================================
  function showScreen(target, { pushHistory = true } = {}) {
    const toEditor = target === 'editor';
    homeScreen.classList.toggle('screen--active', !toEditor);
    homeScreen.setAttribute('aria-hidden', String(toEditor));
    editorScreen.classList.toggle('screen--active', toEditor);
    editorScreen.setAttribute('aria-hidden', String(!toEditor));

    if (toEditor && pushHistory) {
      try {
        if (history.state?.screen !== 'editor') {
          history.pushState({ screen: 'editor' }, '');
        }
      } catch (_) {}
    }

    if (!toEditor) {
      pausePlayback();
      updateHomeResumeButton();
    } else {
      requestAnimationFrame(() => {
        updateTimelineSpacers();
        renderRuler();
        syncTimelineScrollToTime(state.currentTime);
      });
    }
  }

  window.addEventListener('popstate', () => {
    if (editorScreen.classList.contains('screen--active')) {
      showScreen('home', { pushHistory: false });
    }
  });

  window.__vseHandleBack = () => {
    if (editorScreen.classList.contains('screen--active')) {
      showScreen('home', { pushHistory: false });
      return true;
    }
    return false;
  };

  function updateHomeResumeButton() {
    if (state.clips.length > 0) {
      resumeProjectBtn.classList.remove('hidden');
      resumeProjectLabel.textContent = `Continue Project (${state.clips.length} clip${state.clips.length === 1 ? '' : 's'})`;
    } else {
      resumeProjectBtn.classList.add('hidden');
    }
  }

  function resetProject() {
    pausePlayback();
    state.clips.forEach((clip) => {
      if (clip.url) {
        try {
          URL.revokeObjectURL(clip.url);
        } catch (_) {}
      }
    });
    state.clips = [];
    state.totalDuration = 0;
    state.currentTime = 0;
    state.selectedClipId = null;
    state.activeClipId = null;
    state.pxPerSecond = BASE_PX_PER_SEC;

    previewVideo.pause();
    previewVideo.removeAttribute('src');
    previewVideo.load();
    preloadVideo.removeAttribute('src');
    preloadVideo.load();

    renderAll();
  }

  // =========================================================
  // VIDEO IMPORT & THUMBNAIL EXTRACTION
  // =========================================================
  function triggerFilePicker() {
    fileInput.value = '';
    fileInput.click();
  }

  function loadVideoMetadataAndThumbnails(file) {
    return new Promise((resolve, reject) => {
      const url = URL.createObjectURL(file);
      const probe = document.createElement('video');
      probe.preload = 'metadata';
      probe.muted = true;
      probe.playsInline = true;
      probe.src = url;

      let settled = false;
      const cleanupProbe = () => {
        probe.onloadedmetadata = null;
        probe.onerror = null;
        probe.onseeked = null;
      };

      const fail = (reason) => {
        if (settled) return;
        settled = true;
        cleanupProbe();
        try {
          URL.revokeObjectURL(url);
        } catch (_) {}
        reject(new Error(reason));
      };

      const timeoutId = setTimeout(() => fail('Timed out loading video'), 15000);

      probe.onerror = () => {
        clearTimeout(timeoutId);
        fail(`Could not decode "${file.name}"`);
      };

      probe.onloadedmetadata = async () => {
        clearTimeout(timeoutId);
        const duration = Number.isFinite(probe.duration) && probe.duration > 0 ? probe.duration : 0;
        if (duration <= 0) {
          fail(`"${file.name}" has zero duration`);
          return;
        }

        const thumbCount = clamp(Math.ceil(duration / 2), 2, 10);
        const thumbnails = await extractThumbnails(probe, duration, thumbCount);

        if (settled) return;
        settled = true;
        cleanupProbe();

        resolve({
          id: `clip-${state.nextClipSeq++}`,
          name: file.name || `Clip ${state.nextClipSeq}`,
          file,
          url,
          duration,
          width: probe.videoWidth || 1280,
          height: probe.videoHeight || 720,
          thumbnails,
          startTime: 0,
          endTime: duration
        });
      };
    });
  }

  async function extractThumbnails(videoEl, duration, count) {
    const frames = [];
    const canvas = document.createElement('canvas');
    const targetHeight = 96;
    const aspect =
      videoEl.videoWidth > 0 && videoEl.videoHeight > 0
        ? videoEl.videoWidth / videoEl.videoHeight
        : 16 / 9;
    canvas.height = targetHeight;
    canvas.width = Math.max(54, Math.round(targetHeight * aspect));
    const ctx = canvas.getContext('2d');

    if (!ctx) return frames;

    for (let i = 0; i < count; i++) {
      const targetTime = clamp(((i + 0.5) / count) * duration, 0.05, Math.max(0.05, duration - 0.05));
      try {
        await seekProbeTo(videoEl, targetTime);
        ctx.drawImage(videoEl, 0, 0, canvas.width, canvas.height);
        frames.push(canvas.toDataURL('image/jpeg', 0.55));
      } catch (_) {
        // Fallback: skip failing frame cleanly
      }
    }
    return frames;
  }

  function seekProbeTo(videoEl, time) {
    return new Promise((resolve) => {
      let done = false;
      const finish = () => {
        if (done) return;
        done = true;
        videoEl.removeEventListener('seeked', finish);
        resolve();
      };
      videoEl.addEventListener('seeked', finish, { once: true });
      setTimeout(finish, 900);
      try {
        videoEl.currentTime = time;
      } catch (_) {
        finish();
      }
    });
  }

  async function handleFilesSelected(fileList) {
    const files = Array.from(fileList || []);
    if (files.length === 0) return;

    const validFiles = files.filter(isSupportedVideoFile);
    if (validFiles.length === 0) {
      showToast('Please select MP4, MOV, or WebM video files.');
      return;
    }

    pausePlayback();
    importLoader.classList.remove('hidden');
    let importedCount = 0;

    for (let i = 0; i < validFiles.length; i++) {
      const file = validFiles[i];
      importLoaderText.textContent = `Importing ${i + 1} of ${validFiles.length}...`;
      try {
        const clip = await loadVideoMetadataAndThumbnails(file);
        state.clips.push(clip);
        importedCount++;
      } catch (err) {
        console.warn('Video import skipped:', err);
      }
    }

    importLoader.classList.add('hidden');

    if (importedCount === 0) {
      showToast('Unable to load selected video format.');
      return;
    }

    recomputeTimelineBounds();
    if (!state.selectedClipId && state.clips.length > 0) {
      state.selectedClipId = state.clips[0].id;
    }

    renderAll();
    seekToGlobalTime(state.currentTime, { syncScroll: true, forceReload: state.activeClipId === null });
    showToast(`Added ${importedCount} clip${importedCount === 1 ? '' : 's'}`);
  }

  function recomputeTimelineBounds() {
    let cursor = 0;
    state.clips.forEach((clip) => {
      clip.startTime = cursor;
      clip.endTime = cursor + clip.duration;
      cursor = clip.endTime;
    });
    state.totalDuration = cursor;
    state.currentTime = clamp(state.currentTime, 0, state.totalDuration);
  }

  // =========================================================
  // RENDERING
  // =========================================================
  function renderAll() {
    const hasClips = state.clips.length > 0;

    clipCountBadge.textContent = `${state.clips.length} clip${state.clips.length === 1 ? '' : 's'}`;
    previewEmpty.classList.toggle('hidden', hasClips);
    previewVideo.classList.toggle('hidden', !hasClips);

    playPauseBtn.disabled = !hasClips;
    seekBar.disabled = !hasClips;

    seekBar.max = String(state.totalDuration || 0);
    totalTimeLabel.textContent = formatTime(state.totalDuration);

    updateTimelineSpacers();
    renderClips();
    renderRuler();
    updateSelectionUI();
    updateTimeAndSeekUI();
    updateZoomUI();
  }

  function updateTimelineSpacers() {
    const viewportWidth = timelineViewport.clientWidth || window.innerWidth;
    const halfWidth = Math.max(0, Math.floor(viewportWidth / 2));
    spacerLeft.style.width = `${halfWidth}px`;
    spacerRight.style.width = `${Math.max(halfWidth, 90)}px`;
  }

  function renderClips() {
    clipsContainer.innerHTML = '';

    state.clips.forEach((clip) => {
      const block = document.createElement('div');
      block.className = 'clip-block';
      if (clip.id === state.selectedClipId) {
        block.classList.add('clip-block--selected');
      }
      block.dataset.clipId = clip.id;
      block.style.width = `${Math.max(24, clip.duration * state.pxPerSecond)}px`;
      block.setAttribute('role', 'button');
      block.setAttribute('tabindex', '0');
      block.setAttribute('aria-label', `${clip.name}, ${clip.duration.toFixed(1)} seconds`);

      const thumbsRow = document.createElement('div');
      thumbsRow.className = 'clip-thumbs';

      if (clip.thumbnails.length > 0) {
        const blockWidth = Math.max(24, clip.duration * state.pxPerSecond);
        const targetImgCount = Math.max(1, Math.ceil(blockWidth / 52));
        for (let i = 0; i < targetImgCount; i++) {
          const thumbIndex = Math.min(
            clip.thumbnails.length - 1,
            Math.floor((i / targetImgCount) * clip.thumbnails.length)
          );
          const img = document.createElement('img');
          img.className = 'clip-thumb-img';
          img.src = clip.thumbnails[thumbIndex];
          img.alt = '';
          img.draggable = false;
          thumbsRow.appendChild(img);
        }
      }

      const overlay = document.createElement('div');
      overlay.className = 'clip-overlay-info';

      const nameTag = document.createElement('span');
      nameTag.className = 'clip-name-tag';
      nameTag.textContent = clip.name;

      const durTag = document.createElement('span');
      durTag.className = 'clip-duration-tag';
      durTag.textContent = `${clip.duration.toFixed(1)}s`;

      overlay.appendChild(nameTag);
      overlay.appendChild(durTag);
      block.appendChild(thumbsRow);
      block.appendChild(overlay);

      block.addEventListener('click', () => {
        selectClip(clip.id);
      });

      block.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          selectClip(clip.id);
        }
      });

      clipsContainer.appendChild(block);
    });
  }

  function renderRuler() {
    timelineRuler.innerHTML = '';
    const viewportWidth = timelineViewport.clientWidth || window.innerWidth;
    const halfWidth = Math.floor(viewportWidth / 2);
    const totalSeconds = Math.max(state.totalDuration, 5);

    let step = 1;
    if (state.pxPerSecond < 28) step = 5;
    else if (state.pxPerSecond < 48) step = 2;
    else if (state.pxPerSecond > 130) step = 0.5;

    for (let t = 0; t <= totalSeconds + step; t += step) {
      const roundedT = Math.round(t * 10) / 10;
      const x = halfWidth + roundedT * state.pxPerSecond;
      const isMajor = Math.abs(roundedT % (step >= 2 ? step : 2)) < 0.01 || roundedT === 0;

      const tick = document.createElement('div');
      tick.className = isMajor ? 'ruler-tick ruler-tick--major' : 'ruler-tick';
      tick.style.left = `${x}px`;
      timelineRuler.appendChild(tick);

      if (isMajor) {
        const label = document.createElement('span');
        label.className = 'ruler-label';
        label.style.left = `${x}px`;
        label.textContent = formatRulerTime(roundedT);
        timelineRuler.appendChild(label);
      }
    }
  }

  function selectClip(clipId) {
    state.selectedClipId = clipId;
    const blocks = clipsContainer.querySelectorAll('.clip-block');
    blocks.forEach((el) => {
      el.classList.toggle('clip-block--selected', el.dataset.clipId === clipId);
    });
    updateSelectionUI();
  }

  function updateSelectionUI() {
    const clip = state.clips.find((c) => c.id === state.selectedClipId);
    if (clip) {
      selectedClipPill.classList.add('selected-clip-pill--active');
      selectedClipText.textContent = `${clip.name} (${clip.duration.toFixed(1)}s)`;
    } else {
      selectedClipPill.classList.remove('selected-clip-pill--active');
      selectedClipText.textContent = state.clips.length > 0 ? 'Tap a clip to select' : 'No clip selected';
    }
  }

  function updateTimeAndSeekUI() {
    currentTimeLabel.textContent = formatTime(state.currentTime);
    totalTimeLabel.textContent = formatTime(state.totalDuration);

    const progressPct =
      state.totalDuration > 0 ? clamp((state.currentTime / state.totalDuration) * 100, 0, 100) : 0;
    seekBar.value = String(state.currentTime);
    seekBar.style.setProperty('--seek-progress', `${progressPct}%`);
  }

  function updateZoomUI() {
    const factor = state.pxPerSecond / BASE_PX_PER_SEC;
    zoomLevelLabel.textContent = `${factor.toFixed(1)}x`;
  }

  // =========================================================
  // SEQUENTIAL CLIP PLAYBACK & SEEKING
  // =========================================================
  function findClipAtTime(globalTime) {
    if (state.clips.length === 0) return null;
    const clamped = clamp(globalTime, 0, state.totalDuration);
    for (let i = 0; i < state.clips.length; i++) {
      const clip = state.clips[i];
      if (clamped < clip.endTime || i === state.clips.length - 1) {
        return { clip, index: i, localTime: clamp(clamped - clip.startTime, 0, clip.duration) };
      }
    }
    return null;
  }

  function preloadNextClip(currentIndex) {
    const nextClip = state.clips[currentIndex + 1];
    if (nextClip && preloadVideo.getAttribute('data-clip-id') !== nextClip.id) {
      preloadVideo.setAttribute('data-clip-id', nextClip.id);
      preloadVideo.src = nextClip.url;
      preloadVideo.load();
    }
  }

  function seekToGlobalTime(globalTime, { syncScroll = true, forceReload = false } = {}) {
    if (state.clips.length === 0) return;

    state.currentTime = clamp(globalTime, 0, state.totalDuration);
    updateTimeAndSeekUI();

    if (syncScroll) {
      syncTimelineScrollToTime(state.currentTime);
    }

    const match = findClipAtTime(state.currentTime);
    if (!match) return;

    const { clip, index, localTime } = match;
    preloadNextClip(index);

    const needsSourceSwap = forceReload || state.activeClipId !== clip.id;
    if (needsSourceSwap) {
      state.activeClipId = clip.id;
      previewVideo.src = clip.url;
      previewVideo.load();

      const onMeta = () => {
        try {
          previewVideo.currentTime = localTime;
        } catch (_) {}
        if (state.isPlaying) {
          safePlayVideo();
        }
      };

      if (previewVideo.readyState >= 1) {
        onMeta();
      } else {
        previewVideo.addEventListener('loadedmetadata', onMeta, { once: true });
      }
    } else {
      if (Math.abs(previewVideo.currentTime - localTime) > 0.03) {
        try {
          previewVideo.currentTime = localTime;
        } catch (_) {}
      }
    }
  }

  function safePlayVideo() {
    const playPromise = previewVideo.play();
    if (playPromise && typeof playPromise.catch === 'function') {
      playPromise.catch((err) => {
        if (err && err.name !== 'AbortError') {
          console.warn('Playback interrupted:', err);
        }
      });
    }
  }

  function startPlayback() {
    if (state.clips.length === 0) return;

    if (state.currentTime >= state.totalDuration - 0.04) {
      seekToGlobalTime(0, { syncScroll: true });
    }

    state.isPlaying = true;
    playIcon.classList.add('hidden');
    pauseIcon.classList.remove('hidden');
    playPauseBtn.setAttribute('aria-label', 'Pause');

    const match = findClipAtTime(state.currentTime);
    if (match && state.activeClipId !== match.clip.id) {
      seekToGlobalTime(state.currentTime, { syncScroll: false });
    } else {
      safePlayVideo();
    }

    startPlaybackLoop();
  }

  function pausePlayback() {
    if (!state.isPlaying && previewVideo.paused) return;
    state.isPlaying = false;
    playIcon.classList.remove('hidden');
    pauseIcon.classList.add('hidden');
    playPauseBtn.setAttribute('aria-label', 'Play');

    if (state.playbackRafId) {
      cancelAnimationFrame(state.playbackRafId);
      state.playbackRafId = null;
    }

    try {
      previewVideo.pause();
    } catch (_) {}
  }

  function startPlaybackLoop() {
    if (state.playbackRafId) {
      cancelAnimationFrame(state.playbackRafId);
    }

    const tick = () => {
      if (!state.isPlaying) return;

      const activeClipIndex = state.clips.findIndex((c) => c.id === state.activeClipId);
      const activeClip = state.clips[activeClipIndex];

      if (activeClip) {
        const localTime = clamp(previewVideo.currentTime || 0, 0, activeClip.duration);
        state.currentTime = clamp(activeClip.startTime + localTime, 0, state.totalDuration);

        updateTimeAndSeekUI();
        syncTimelineScrollToTime(state.currentTime);

        // Advance smoothly to next clip near end
        if (previewVideo.ended || localTime >= activeClip.duration - 0.03) {
          advanceToNextClipOrStop(activeClipIndex);
          return;
        }
      }

      state.playbackRafId = requestAnimationFrame(tick);
    };

    state.playbackRafId = requestAnimationFrame(tick);
  }

  function advanceToNextClipOrStop(currentIndex) {
    const nextIndex = currentIndex + 1;
    if (nextIndex < state.clips.length) {
      const nextClip = state.clips[nextIndex];
      state.activeClipId = nextClip.id;
      state.currentTime = nextClip.startTime;
      updateTimeAndSeekUI();
      syncTimelineScrollToTime(state.currentTime);
      preloadNextClip(nextIndex);

      previewVideo.src = nextClip.url;
      previewVideo.load();
      const onReady = () => {
        try {
          previewVideo.currentTime = 0;
        } catch (_) {}
        if (state.isPlaying) {
          safePlayVideo();
          startPlaybackLoop();
        }
      };

      if (previewVideo.readyState >= 1) {
        onReady();
      } else {
        previewVideo.addEventListener('loadedmetadata', onReady, { once: true });
      }
    } else {
      state.currentTime = state.totalDuration;
      updateTimeAndSeekUI();
      syncTimelineScrollToTime(state.currentTime);
      pausePlayback();
    }
  }

  previewVideo.addEventListener('ended', () => {
    if (!state.isPlaying) return;
    const currentIndex = state.clips.findIndex((c) => c.id === state.activeClipId);
    if (currentIndex !== -1) {
      advanceToNextClipOrStop(currentIndex);
    } else {
      pausePlayback();
    }
  });

  // =========================================================
  // TIMELINE SCROLL <-> PLAYHEAD SYNC & PINCH ZOOM
  // =========================================================
  function syncTimelineScrollToTime(time) {
    const targetScrollLeft = clamp(time, 0, state.totalDuration) * state.pxPerSecond;
    if (Math.abs(timelineScroll.scrollLeft - targetScrollLeft) < 0.5) return;
    state.isProgrammaticScroll = true;
    timelineScroll.scrollLeft = targetScrollLeft;
    requestAnimationFrame(() => {
      state.isProgrammaticScroll = false;
    });
  }

  function scheduleScrubSeek(targetTime) {
    state.pendingSeekTime = targetTime;
    if (state.seekRafId) return;
    state.seekRafId = requestAnimationFrame(() => {
      state.seekRafId = null;
      if (state.pendingSeekTime !== null) {
        seekToGlobalTime(state.pendingSeekTime, { syncScroll: false });
        state.pendingSeekTime = null;
      }
    });
  }

  timelineScroll.addEventListener(
    'scroll',
    () => {
      if (state.isProgrammaticScroll || state.isPinching || state.clips.length === 0) return;

      if (state.isPlaying) {
        pausePlayback();
      }

      const maxScroll = state.totalDuration * state.pxPerSecond;
      const clampedScroll = clamp(timelineScroll.scrollLeft, 0, maxScroll);
      const newTime = clampedScroll / state.pxPerSecond;

      state.currentTime = newTime;
      updateTimeAndSeekUI();
      scheduleScrubSeek(newTime);
    },
    { passive: true }
  );

  function setTimelineZoom(newPxPerSecond) {
    const anchorTime = state.currentTime;
    state.pxPerSecond = clamp(newPxPerSecond, MIN_PX_PER_SEC, MAX_PX_PER_SEC);
    renderClips();
    renderRuler();
    updateZoomUI();
    syncTimelineScrollToTime(anchorTime);
  }

  function getTouchDistance(t1, t2) {
    const dx = t1.clientX - t2.clientX;
    const dy = t1.clientY - t2.clientY;
    return Math.hypot(dx, dy);
  }

  timelineViewport.addEventListener(
    'touchstart',
    (e) => {
      if (e.touches.length === 2) {
        state.isPinching = true;
        state.pinchStartDist = getTouchDistance(e.touches[0], e.touches[1]);
        state.pinchStartPxPerSec = state.pxPerSecond;
        timelineScroll.style.touchAction = 'none';
        if (state.isPlaying) pausePlayback();
      }
    },
    { passive: true }
  );

  timelineViewport.addEventListener(
    'touchmove',
    (e) => {
      if (!state.isPinching || e.touches.length !== 2) return;
      e.preventDefault();
      const dist = getTouchDistance(e.touches[0], e.touches[1]);
      if (state.pinchStartDist > 0) {
        const scale = dist / state.pinchStartDist;
        setTimelineZoom(state.pinchStartPxPerSec * scale);
      }
    },
    { passive: false }
  );

  timelineViewport.addEventListener(
    'touchend',
    (e) => {
      if (state.isPinching && e.touches.length < 2) {
        state.isPinching = false;
        timelineScroll.style.touchAction = 'pan-x';
      }
    },
    { passive: true }
  );

  timelineViewport.addEventListener(
    'wheel',
    (e) => {
      if (e.ctrlKey || e.metaKey) {
        e.preventDefault();
        const factor = e.deltaY < 0 ? 1.12 : 0.89;
        setTimelineZoom(state.pxPerSecond * factor);
      }
    },
    { passive: false }
  );

  // =========================================================
  // EVENT BINDINGS
  // =========================================================
  newProjectBtn.addEventListener('click', () => {
    resetProject();
    showScreen('editor');
  });

  resumeProjectBtn.addEventListener('click', () => {
    showScreen('editor');
  });

  backHomeBtn.addEventListener('click', () => {
    showScreen('home');
  });

  importVideosBtn.addEventListener('click', triggerFilePicker);
  emptyImportBtn.addEventListener('click', triggerFilePicker);
  timelineAddBtn.addEventListener('click', triggerFilePicker);

  fileInput.addEventListener('change', (e) => {
    handleFilesSelected(e.target.files);
  });

  playPauseBtn.addEventListener('click', () => {
    if (state.isPlaying) {
      pausePlayback();
    } else {
      startPlayback();
    }
  });

  seekBar.addEventListener('input', (e) => {
    if (state.clips.length === 0) return;
    if (state.isPlaying) pausePlayback();
    state.isScrubbingSeekBar = true;
    const targetTime = parseFloat(e.target.value) || 0;
    seekToGlobalTime(targetTime, { syncScroll: true });
  });

  seekBar.addEventListener('change', () => {
    state.isScrubbingSeekBar = false;
  });

  zoomInBtn.addEventListener('click', () => {
    setTimelineZoom(state.pxPerSecond * 1.25);
  });

  zoomOutBtn.addEventListener('click', () => {
    setTimelineZoom(state.pxPerSecond * 0.8);
  });

  window.addEventListener('resize', () => {
    if (editorScreen.classList.contains('screen--active')) {
      updateTimelineSpacers();
      renderRuler();
      syncTimelineScrollToTime(state.currentTime);
    }
  });

  // =========================================================
  // PWA INSTALLATION & SERVICE WORKER
  // =========================================================
  function updateOnlineBadge() {
    if (!offlineBadge) return;
    offlineBadge.textContent = navigator.onLine ? 'Offline Ready' : 'Offline Mode';
  }

  window.addEventListener('online', updateOnlineBadge);
  window.addEventListener('offline', updateOnlineBadge);

  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    state.deferredInstallPrompt = e;
    installPwaBtn.classList.remove('hidden');
  });

  installPwaBtn.addEventListener('click', async () => {
    if (!state.deferredInstallPrompt) return;
    state.deferredInstallPrompt.prompt();
    try {
      await state.deferredInstallPrompt.userChoice;
    } catch (_) {}
    state.deferredInstallPrompt = null;
    installPwaBtn.classList.add('hidden');
  });

  window.addEventListener('appinstalled', () => {
    installPwaBtn.classList.add('hidden');
    state.deferredInstallPrompt = null;
  });

  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('./sw.js', { scope: './' }).catch((err) => {
        console.warn('Service worker registration skipped:', err);
      });
    });
  }

  updateOnlineBadge();
  renderAll();
})();
