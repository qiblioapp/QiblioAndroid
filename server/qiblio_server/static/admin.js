// Qıblio admin — progressive enhancement only (the panel works without JavaScript).
// Asks for an extra confirmation on critical forms marked with data-confirm.
document.addEventListener("submit", function (event) {
  var form = event.target;
  if (!(form instanceof HTMLFormElement)) return;
  var message = form.getAttribute("data-confirm");
  if (message && !window.confirm(message)) {
    event.preventDefault();
    return;
  }
  // Prevent accidental double submission.
  var buttons = form.querySelectorAll("button[type=submit]");
  window.setTimeout(function () { buttons.forEach(function (b) { b.disabled = true; }); }, 0);
  window.setTimeout(function () { buttons.forEach(function (b) { b.disabled = false; }); }, 4000);
}, true);
