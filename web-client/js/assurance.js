// Espace Assurance — Appels SOAP via /api/soap

function initAssuranceSpace() {
  const form = document.getElementById("form-soap-droits");
  form.addEventListener("submit", verifierDroitsCnamSoap);
}

function getXmlTagText(xmlDoc, tagName) {
  const nsNodes = xmlDoc.getElementsByTagNameNS("*", tagName);
  if (nsNodes.length > 0) return nsNodes[0].textContent;
  const nodes = xmlDoc.getElementsByTagName(tagName);
  return nodes.length > 0 ? nodes[0].textContent : "";
}

async function verifierDroitsCnamSoap(e) {
  e.preventDefault();
  const cnam = escapeHtml(document.getElementById("soap-cnam").value.trim());
  const codeActe = escapeHtml(document.getElementById("soap-code-acte").value);
  const resultBox = document.getElementById("soap-droits-result");
  const reqBox = document.getElementById("soap-xml-req");
  const respBox = document.getElementById("soap-xml-resp");

  const envelope = `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:tns="http://smarthealthcare.tn/dossier">
   <soapenv:Header/>
   <soapenv:Body>
      <tns:verifierDroitsCNAMRequest>
         <tns:identifiantCnam>${cnam}</tns:identifiantCnam>
         <tns:codeActe>${codeActe}</tns:codeActe>
      </tns:verifierDroitsCNAMRequest>
   </soapenv:Body>
</soapenv:Envelope>`;

  if (reqBox) reqBox.textContent = envelope;
  if (respBox) respBox.textContent = "En attente de réponse...";
  resultBox.innerHTML = `<span class="muted">Envoi de l'enveloppe SOAP...</span>`;

  try {
    const xmlText = await soapRequest(envelope);
    if (respBox) respBox.textContent = xmlText;

    const doc = new DOMParser().parseFromString(xmlText, "text/xml");
    const droitsOuverts = getXmlTagText(doc, "droitsOuverts") === "true";
    const taux = getXmlTagText(doc, "tauxRemboursement");
    const message = getXmlTagText(doc, "message");

    resultBox.innerHTML = `
      <div>
        <strong>Droits ouverts :</strong>
        <span class="badge ${droitsOuverts ? "badge-ok" : "badge-erreur"}">
          ${droitsOuverts ? "OUI" : "NON"}
        </span>
      </div>
      <div style="margin-top:0.4rem;">
        <strong>Taux de remboursement :</strong> ${escapeHtml(taux || "0")} %
      </div>
      <div style="margin-top:0.4rem;">
        <strong>Message CNAM :</strong> ${escapeHtml(message)}
      </div>
    `;
  } catch (err) {
    if (respBox) respBox.textContent = `Erreur : ${err.message}`;
    resultBox.innerHTML = `<span class="badge badge-erreur">ERREUR</span> ${escapeHtml(err.message)}`;
  }
}
