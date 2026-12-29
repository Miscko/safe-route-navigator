import { searchPlaces } from "./api.js";

const DEBOUNCE_MS = 400;
const MIN_QUERY_LENGTH = 3;

export function attachAutocomplete(input, { onSelect }) {
  const list = document.getElementById(input.getAttribute("aria-controls"));
  const state = input.parentElement.querySelector(".field-state");
  let selectedPlace = null;
  let debounceTimer;
  let controller;
  let requestSequence = 0;
  let activeIndex = -1;
  let suggestions = [];

  function closeList() {
    list.replaceChildren();
    list.classList.remove("is-open");
    input.setAttribute("aria-expanded", "false");
    input.removeAttribute("aria-activedescendant");
    activeIndex = -1;
  }

  function setStatus(message = "") {
    state.textContent = message;
  }

  function selectSuggestion(place) {
    selectedPlace = place;
    input.value = place.displayName;
    setStatus("✓");
    closeList();
    onSelect(place);
  }

  function renderSuggestions(places, sequence) {
    if (sequence !== requestSequence || document.activeElement !== input) return;
    suggestions = places.slice(0, 5);
    list.replaceChildren();
    if (suggestions.length === 0) {
      const empty = document.createElement("div");
      empty.className = "suggestion-message";
      empty.textContent = "Місць не знайдено";
      list.append(empty);
      list.classList.add("is-open");
      input.setAttribute("aria-expanded", "true");
      setStatus("");
      return;
    }

    suggestions.forEach((place, index) => {
      const option = document.createElement("button");
      option.type = "button";
      option.className = "suggestion-option";
      option.id = `${input.id}-option-${index}`;
      option.setAttribute("role", "option");
      option.setAttribute("aria-selected", "false");

      const name = document.createElement("span");
      name.className = "suggestion-name";
      name.textContent = place.name;
      const displayName = document.createElement("span");
      displayName.className = "suggestion-detail";
      displayName.textContent = place.displayName;
      option.append(name, displayName);
      option.addEventListener("mousedown", event => event.preventDefault());
      option.addEventListener("click", () => selectSuggestion(place));
      list.append(option);
    });
    list.classList.add("is-open");
    input.setAttribute("aria-expanded", "true");
    setStatus("");
  }

  function setActive(nextIndex) {
    const options = [...list.querySelectorAll('[role="option"]')];
    if (options.length === 0) return;
    activeIndex = (nextIndex + options.length) % options.length;
    options.forEach((option, index) => option.setAttribute("aria-selected", String(index === activeIndex)));
    input.setAttribute("aria-activedescendant", options[activeIndex].id);
  }

  async function lookup(query, sequence) {
    controller = new AbortController();
    setStatus("Шукаємо…");
    try {
      const places = await searchPlaces(query, { limit: 5, language: "en", signal: controller.signal });
      renderSuggestions(places, sequence);
    } catch (error) {
      if (error.name === "AbortError" || sequence !== requestSequence) return;
      renderMessage("Пошук місць тимчасово недоступний. Спробуйте ще раз.", sequence);
    }
  }

  function renderMessage(message, sequence) {
    if (sequence !== requestSequence || document.activeElement !== input) return;
    const item = document.createElement("div");
    item.className = "suggestion-message";
    item.setAttribute("role", "status");
    item.textContent = message;
    list.replaceChildren(item);
    list.classList.add("is-open");
    input.setAttribute("aria-expanded", "true");
    setStatus("");
  }

  input.addEventListener("input", () => {
    selectedPlace = null;
    onSelect(null);
    setStatus("");
    clearTimeout(debounceTimer);
    if (controller) controller.abort();
    requestSequence += 1;
    const sequence = requestSequence;
    const query = input.value.trim();
    if (query.length < MIN_QUERY_LENGTH) {
      closeList();
      return;
    }
    debounceTimer = setTimeout(() => lookup(query, sequence), DEBOUNCE_MS);
  });

  input.addEventListener("keydown", event => {
    if (event.key === "ArrowDown" && list.classList.contains("is-open")) {
      event.preventDefault();
      setActive(activeIndex + 1);
    } else if (event.key === "ArrowUp" && list.classList.contains("is-open")) {
      event.preventDefault();
      setActive(activeIndex <= 0 ? list.querySelectorAll('[role="option"]').length - 1 : activeIndex - 1);
    } else if (event.key === "Enter" && activeIndex >= 0 && suggestions[activeIndex]) {
      event.preventDefault();
      selectSuggestion(suggestions[activeIndex]);
    } else if (event.key === "Escape") {
      closeList();
    }
  });

  input.addEventListener("blur", () => {
    window.setTimeout(closeList, 120);
  });

  return {
    getSelection: () => selectedPlace,
    reset: () => {
      selectedPlace = null;
      input.value = "";
      setStatus("");
      if (controller) controller.abort();
      clearTimeout(debounceTimer);
      requestSequence += 1;
      closeList();
    }
  };
}
