document.addEventListener("DOMContentLoaded", () => {
    const modeRadios = document.querySelectorAll('input[name="selectionMode"]');
    const topicBlock = document.getElementById("topicSelectBlock");
    const customTopicBlock = document.getElementById("customTopicBlock");
    const topicSelect = document.getElementById("topicId");
    const proposedTitleInput = document.getElementById("proposedTitle");

    if (!modeRadios.length || !topicBlock || !customTopicBlock) {
        return;
    }

    const syncMode = () => {
        const selected = document.querySelector('input[name="selectionMode"]:checked');
        const mode = selected ? selected.value : "LIST";

        topicBlock.classList.toggle("d-none", mode !== "LIST");
        customTopicBlock.classList.toggle("d-none", mode !== "CUSTOM");

        if (mode !== "LIST" && topicSelect) {
            topicSelect.value = "";
        }
        if (mode !== "CUSTOM" && proposedTitleInput) {
            proposedTitleInput.value = "";
        }
    };

    modeRadios.forEach(radio => radio.addEventListener("change", syncMode));
    syncMode();
});
