const orderId = new URLSearchParams(window.location.search).get("orderId");

const payButton = document.getElementById("payButton");
const loadButton = document.getElementById("loadButton");
const tokenInput = document.getElementById("token");
const messageElement = document.getElementById("message");
const amountElement = document.getElementById("amount");
const totalAmountElement = document.getElementById("totalAmount");

let paymentDetails = null;
let jwtToken = null;

document.getElementById("orderId").textContent = orderId || "--";

function showMessage(message, type) {
    messageElement.textContent = message;
    messageElement.className = type;
}

function formatAmount(amount) {
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR"
    }).format(amount / 100);
}

async function loadPayment() {
    jwtToken = tokenInput.value.trim();
    paymentDetails = null;

    payButton.disabled = true;
    payButton.textContent = "Pay Now";
    amountElement.textContent = "--";
    totalAmountElement.textContent = "--";

    if (!orderId || !jwtToken) {
        showMessage("Order ID and JWT token are required.", "error");
        return;
    }

    loadButton.disabled = true;

    try {
        const response = await fetch(
            `/api/payments/order/${encodeURIComponent(orderId)}`,
            {
                headers: {
                    Authorization: `Bearer ${jwtToken}`
                }
            }
        );

        if (!response.ok) {
            throw new Error("Unable to load payment details.");
        }

        paymentDetails = await response.json();

        const amount = formatAmount(paymentDetails.amount);

        amountElement.textContent = amount;
        totalAmountElement.textContent = amount;
        payButton.textContent = `Pay ${amount}`;
        payButton.disabled = false;

        showMessage("Order loaded successfully.", "success");

    } catch (error) {
        showMessage(error.message, "error");
    } finally {
        loadButton.disabled = false;
    }
}

function makePayment() {
    if (!paymentDetails) {
        showMessage("Please load your order first.", "error");
        return;
    }

    if (typeof Razorpay === "undefined") {
        showMessage("Unable to load Razorpay Checkout.", "error");
        return;
    }

    payButton.disabled = true;
    loadButton.disabled = true;

    const options = {
        key: paymentDetails.keyId,
        amount: paymentDetails.amount,
        currency: paymentDetails.currency,
        name: "Aves Ecommerce",
        description: `Payment for Order #${orderId}`,
        order_id: paymentDetails.razorpayOrderId,
        handler: verifyPayment,
        theme: {
            color: "#2874f0"
        },
        modal: {
            ondismiss: () => {
                showMessage("Payment window closed.", "error");
                payButton.disabled = false;
                loadButton.disabled = false;
            }
        }
    };

    try {
        const razorpay = new Razorpay(options);

        razorpay.on("payment.failed", response => {
            showMessage(
                response.error.description || "Payment failed.",
                "error"
            );
        });

        razorpay.open();

    } catch (error) {
        showMessage(error.message, "error");
        payButton.disabled = false;
        loadButton.disabled = false;
    }
}

async function verifyPayment(response) {
    payButton.disabled = true;
    loadButton.disabled = true;

    showMessage("Verifying payment...", "");

    try {
        const result = await fetch("/api/payments/verify", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                Authorization: `Bearer ${jwtToken}`
            },
            body: JSON.stringify({
                razorpay_order_id: response.razorpay_order_id,
                razorpay_payment_id: response.razorpay_payment_id,
                razorpay_signature: response.razorpay_signature
            })
        });

        if (!result.ok) {
            throw new Error("Payment verification unsuccessful.");
        }

        const data = await result.json();

        if (data.status !== "SUCCESS") {
            throw new Error("Payment confirmation is pending.");
        }

        showMessage(
            `Payment successful! Order #${orderId} confirmed.`,
            "success"
        );

        payButton.textContent = "Payment Successful";
        tokenInput.value = "";
        jwtToken = null;
        paymentDetails = null;

    } catch (error) {
        showMessage(
            "Payment could not be confirmed. Check your order status before retrying.",
            "error"
        );

        payButton.textContent = "Verification Pending";
    }
}