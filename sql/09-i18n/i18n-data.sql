-- Notification and API-error templates for the eight demo locales. The block
-- only runs on an empty table, so restarting the stack never duplicates rows.
INSERT INTO i18n_message (message_code, lang, template)
SELECT seed.message_code, seed.lang, seed.template
FROM (
    SELECT 'NOTIFICATION_DISPATCH_CREATED' AS message_code, 'en' AS lang, 'Dispatch order {orderNo} created for container {containerNo}.' AS template
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'zh-CN', '调度单 {orderNo} 已创建，集装箱 {containerNo}。'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'bn', 'কন্টেইনার {containerNo}-এর জন্য ডিসপ্যাচ অর্ডার {orderNo} তৈরি হয়েছে।'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'nl', 'Opdracht {orderNo} is aangemaakt voor container {containerNo}.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'de', 'Dispositionsauftrag {orderNo} für Container {containerNo} wurde erstellt.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'fr', 'Ordre de répartition {orderNo} créé pour le conteneur {containerNo}.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'es', 'Orden de despacho {orderNo} creada para el contenedor {containerNo}.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CREATED', 'pt', 'Ordem de despacho {orderNo} criada para o contêiner {containerNo}.'

    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'en', 'Dispatch order {orderNo} has been cancelled.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'zh-CN', '调度单 {orderNo} 已取消。'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'bn', 'ডিসপ্যাচ অর্ডার {orderNo} বাতিল করা হয়েছে।'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'nl', 'Opdracht {orderNo} is geannuleerd.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'de', 'Dispositionsauftrag {orderNo} wurde storniert.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'fr', 'L''ordre de répartition {orderNo} a été annulé.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'es', 'La orden de despacho {orderNo} ha sido cancelada.'
    UNION ALL SELECT 'NOTIFICATION_DISPATCH_CANCELLED', 'pt', 'A ordem de despacho {orderNo} foi cancelada.'

    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'en', 'Container {containerNo} is on customs HOLD.'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'zh-CN', '集装箱 {containerNo} 处于海关扣留状态。'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'bn', 'কন্টেইনার {containerNo} কাস্টমস হোল্ডে আছে।'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'nl', 'Container {containerNo} staat op douanevasthouding.'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'de', 'Container {containerNo} ist beim Zoll zurückgehalten.'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'fr', 'Le conteneur {containerNo} est retenu par la douane.'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'es', 'El contenedor {containerNo} está retenido por aduanas.'
    UNION ALL SELECT 'NOTIFICATION_CUSTOMS_HOLD', 'pt', 'O contêiner {containerNo} está retido pela alfândega.'

    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'en', 'Charge {chargeNo} for {amount} {currency} is pending.'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'zh-CN', '费用单 {chargeNo}，金额 {amount} {currency}，待支付。'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'bn', 'চার্জ {chargeNo}, {amount} {currency}, অপেক্ষমাণ।'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'nl', 'Kostenpost {chargeNo} van {amount} {currency} is in afwachting.'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'de', 'Gebühr {chargeNo} über {amount} {currency} ist offen.'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'fr', 'Le frais {chargeNo} de {amount} {currency} est en attente.'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'es', 'El cargo {chargeNo} de {amount} {currency} está pendiente.'
    UNION ALL SELECT 'NOTIFICATION_BILLING_CHARGED', 'pt', 'A cobrança {chargeNo} de {amount} {currency} está pendente.'

    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'en', 'Container {containerNo} is on customs HOLD and cannot be dispatched.'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'zh-CN', '集装箱 {containerNo} 处于海关扣留状态，无法调度。'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'bn', 'কন্টেইনার {containerNo} কাস্টমস হোল্ডে আছে এবং ডিসপ্যাচ করা যাবে না।'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'nl', 'Container {containerNo} staat op douanevasthouding en kan niet worden gedispatcht.'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'de', 'Container {containerNo} ist beim Zoll zurückgehalten und kann nicht disponiert werden.'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'fr', 'Le conteneur {containerNo} est retenu par la douane et ne peut pas être réparti.'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'es', 'El contenedor {containerNo} está retenido por aduanas y no se puede despachar.'
    UNION ALL SELECT 'ERROR_CUSTOMS_HOLD', 'pt', 'O contêiner {containerNo} está retido pela alfândega e não pode ser despachado.'

    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'en', 'Yard clearance {actual} m is below required {required} m.'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'zh-CN', '堆场净空 {actual} 米低于要求的 {required} 米。'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'bn', 'ইয়ার্ড ক্লিয়ারেন্স {actual} মি প্রয়োজনীয় {required} মিটারের কম।'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'nl', 'Yardvrijheid {actual} m is minder dan de vereiste {required} m.'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'de', 'Hofabstand {actual} m liegt unter den erforderlichen {required} m.'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'fr', 'Le dégagement de cour {actual} m est inférieur aux {required} m requis.'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'es', 'El espacio libre en patio {actual} m es inferior a los {required} m requeridos.'
    UNION ALL SELECT 'ERROR_INSUFFICIENT_CLEARANCE', 'pt', 'O afastamento no pátio {actual} m é inferior aos {required} m exigidos.'
) AS seed
WHERE NOT EXISTS (SELECT 1 FROM i18n_message);
