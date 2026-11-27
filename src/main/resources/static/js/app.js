// форма заявки студента: показує потрібні поля залежно від обраного варіанту
document.addEventListener("DOMContentLoaded", () => {
    const radios = document.querySelectorAll('input[name="mode"]');
    if (!radios.length) {
        return;
    }
    const topicBlock = document.getElementById("topicBlock");
    const teacherBlock = document.getElementById("teacherBlock");
    const customBlock = document.getElementById("customBlock");

    const update = () => {
        const mode = document.querySelector('input[name="mode"]:checked').value;
        topicBlock.classList.toggle("d-none", mode !== "LIST");      // тема зі списку: керівник визначається темою
        customBlock.classList.toggle("d-none", mode !== "CUSTOM");
        if (teacherBlock) {                                          // вибір керівника є лише у ВКР
            teacherBlock.classList.toggle("d-none", mode === "LIST");
        }
    };

    radios.forEach(r => r.addEventListener("change", update));
    update();
});
