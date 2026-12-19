document.addEventListener("DOMContentLoaded", () => {
    // 1. Mobile sidebar toggle
    const toggleBtn = document.getElementById("sidebarToggle");
    const sidebar = document.getElementById("sidebarNav");
    if (toggleBtn && sidebar) {
        toggleBtn.addEventListener("click", () => {
            const isOpen = sidebar.classList.toggle("open");
            toggleBtn.setAttribute("aria-expanded", String(isOpen));
        });
    }

    // 2. Product rules hint box on New Loan Application page
    const productSelect = document.getElementById("productSelect");
    const personalHint = document.getElementById("ruleHintPERSONAL");
    const educationHint = document.getElementById("ruleHintEDUCATION");
    if (productSelect && personalHint && educationHint) {
        const updateRuleHint = () => {
            const selected = productSelect.value;
            personalHint.style.display = selected === "PERSONAL" ? "block" : "none";
            educationHint.style.display = selected === "EDUCATION" ? "block" : "none";
        };
        productSelect.addEventListener("change", updateRuleHint);
        updateRuleHint();
    }

    // 3. Enforce mandatory rejection reason before submitting REJECT on Reviewer page
    const reviewForms = document.querySelectorAll(".review-decision-form");
    reviewForms.forEach((form) => {
        const rejectButtons = form.querySelectorAll('button[value="REJECT"]');
        rejectButtons.forEach((btn) => {
            btn.addEventListener("click", (event) => {
                const reasonInput = form.querySelector('input[name="reason"], textarea[name="reason"]');
                if (reasonInput && reasonInput.value.trim() === "") {
                    event.preventDefault();
                    reasonInput.focus();
                    alert("Rejection reason is mandatory when rejecting an application.");
                }
            });
        });
    });
});
