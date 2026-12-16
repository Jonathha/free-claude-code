function renderViewSections(view, sectionById, bySection) {
  
      const container = byId(view.containerId);
      view.sections.forEach((sectionId) => {
        const section = sectionById.get(sectionId);
        const sectionFields = bySection.get(sectionId) || [];
        if (!section || sectionFields.length === 0) return;
  
        const sectionEl = document.createElement("section");
        sectionEl.className = "settings-section";
        sectionEl.id = `section-${section.id}`;
  
        const heading = document.createElement("div");
        heading.className = "section-heading";
        heading.innerHTML = `<div><h3>${section.label}</h3><p>${section.description}</p></div>`;
        if (section.id === "models") {
          const refreshButton = document.createElement("button");
          refreshButton.type = "button";
          refreshButton.className = "secondary-button";
          refreshButton.textContent = "Refresh models";
          refreshButton.dataset.startupCatalog = "true";
          refreshButton.addEventListener("click", () => refreshModelOptions(refreshButton));
          heading.appendChild(refreshButton);
        }
        sectionEl.appendChild(heading);
  
        const grid = document.createElement("div");
        grid.className = "field-grid";
        if (section.id === "models") {
          renderModelRoutes(grid, sectionFields);
        } else {
          sectionFields.forEach((field) => grid.appendChild(renderField(field)));
        }
        sectionEl.appendChild(grid);
  
        if (sectionFields.some((field) => field.advanced)) {
          const toggle = document.createElement("button");
          toggle.type = "button";
          toggle.className = "ghost-button advanced-toggle";
          toggle.textContent = "Show advanced";
          toggle.addEventListener("click", () => {
            const showing = sectionEl.classList.toggle("show-advanced");
            toggle.textContent = showing ? "Hide advanced" : "Show advanced";
          });
          sectionEl.appendChild(toggle);
        }
  
        container.appendChild(sectionEl);
      });
  
}
