import nodemailer from "nodemailer";

/**
 * Envoi d'e-mails (Gmail ou tout serveur SMTP). Configuration dans .env :
 *   SMTP_HOST=smtp.gmail.com  SMTP_PORT=465  SMTP_USER=vous@gmail.com  SMTP_PASS=<mot de passe d'application>
 *   MAIL_FROM="StoreApp <vous@gmail.com>"
 * Sans configuration (développement), l'e-mail est affiché dans le terminal du serveur.
 */
const configured = Boolean(process.env.SMTP_HOST && process.env.SMTP_USER && process.env.SMTP_PASS);
const transport = configured
    ? nodemailer.createTransport({
        host: process.env.SMTP_HOST,
        port: Number(process.env.SMTP_PORT ?? 465),
        secure: Number(process.env.SMTP_PORT ?? 465) === 465,
        auth: { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS },
    })
    : null;

export async function sendMail({ to, subject, text, html }) {
    if (!transport) {
        console.log(`\n📧 [E-MAIL non envoyé : SMTP non configuré]\nÀ : ${to}\nObjet : ${subject}\n${text}\n`);
        return { simulated: true };
    }
    return transport.sendMail({ from: process.env.MAIL_FROM || process.env.SMTP_USER, to, subject, text, html });
}

/** E-mail du code de vérification (HTML simple, lisible sur mobile). */
export function verificationEmail(name, code) {
    const digits = code.split("").map((d) => `<span style="display:inline-block;width:40px;height:52px;line-height:52px;margin:0 3px;border-radius:10px;background:#EEF0FF;color:#3B2FD9;font:700 26px system-ui">${d}</span>`).join("");
    return {
        subject: `${code} est votre code StoreApp`,
        text: `Bonjour ${name},\n\nVotre code de vérification StoreApp : ${code}\nIl expire dans 15 minutes.\n\nSi vous n'avez pas créé de compte, ignorez cet e-mail.`,
        html: `<div style="font-family:system-ui,sans-serif;max-width:480px;margin:auto;padding:24px;color:#1A1733">
            <div style="font-size:22px;font-weight:800;color:#6A5AF9">StoreApp</div>
            <h1 style="font-size:20px">Bonjour ${name.replace(/[<>&]/g, "")} 👋</h1>
            <p>Voici votre code pour vérifier votre adresse e-mail :</p>
            <div style="text-align:center;margin:24px 0">${digits}</div>
            <p style="color:#5F6368;font-size:13px">Il expire dans 15 minutes. Si vous n'avez pas créé de compte StoreApp, ignorez cet e-mail.</p></div>`,
    };
}
