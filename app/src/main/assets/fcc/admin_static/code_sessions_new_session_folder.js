function setNewSessionFolder(folder, manual, lineBreakNotice, path) {
  "use strict";
    const hasLineBreaks = /[\r\n]/.test(path);
    selectedPath = hasLineBreaks ? path : null;
    folder.readOnly = hasLineBreaks;
    folder.value = path.replaceAll("\r", "␍").replaceAll("\n", "␊");
    manual.hidden = !hasLineBreaks;
    lineBreakNotice.textContent = hasLineBreaks
      ? "Line breaks in this folder name are shown as ␍ and ␊."
      : "";
  }