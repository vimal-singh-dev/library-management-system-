package com.libraryos.catalog.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Service
public class BarcodeQrService {

    public record LabelItem(String title, String accessionNumber, String barcode, String callNumber) {}

    public byte[] generateBarcodePng(String code, int width, int height) {
        try {
            Code128Writer writer = new Code128Writer();
            BitMatrix matrix = writer.encode(code, BarcodeFormat.CODE_128, width, height);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to render barcode", e);
        }
    }

    public byte[] generateQrPng(String content, int size) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to render QR code", e);
        }
    }

    public byte[] generatePrintableLabelsPdf(List<LabelItem> items) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 24, 24, 24, 24);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
            Font monoFont = FontFactory.getFont(FontFactory.COURIER_BOLD, 8);
            PdfPTable table = new PdfPTable(3);
            table.setWidthPercentage(100);

            for (LabelItem item : items) {
                PdfPCell cell = new PdfPCell();
                cell.setPadding(8);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                String shortTitle = item.title().length() > 32 ? item.title().substring(0, 32) + "..." : item.title();
                cell.addElement(new Paragraph(shortTitle, titleFont));
                if (item.callNumber() != null && !item.callNumber().isBlank()) {
                    cell.addElement(new Paragraph("Call: " + item.callNumber(), monoFont));
                }
                Image barcodeImg = Image.getInstance(generateBarcodePng(item.barcode(), 180, 48));
                barcodeImg.scaleToFit(140, 40);
                cell.addElement(barcodeImg);
                cell.addElement(new Paragraph(item.accessionNumber(), monoFont));
                table.addCell(cell);
            }
            int rem = items.size() % 3;
            if (rem != 0) {
                for (int i = 0; i < 3 - rem; i++) {
                    table.addCell("");
                }
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build printable labels PDF", e);
        }
    }
}
