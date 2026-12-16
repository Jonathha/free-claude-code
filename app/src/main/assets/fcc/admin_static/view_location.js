function viewFromLocation() {
  return window.location.pathname.split("/")[2] || "providers";
}
