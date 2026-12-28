package com.example.kiosksmc
import com.example.kiosksmc.features.payment.ui.*
import org.junit.Assert.*
import org.junit.Test
class SePayNavigationTest {
 @Test fun localCheckoutUsesHttpOnlyInDebugAndProviderUsesHttps() {
 val base="http://10.0.2.2:7816/"
 val path="payments/sepay/checkout/11111111-1111-1111-1111-111111111111"
 assertTrue(validInitialCheckout(base+path,base,true))
 assertFalse(validInitialCheckout(base+path,base,false))
 assertFalse(validInitialCheckout("https://10.0.2.2:7816/"+path,base,true))
 assertTrue(allowedCheckoutNavigation("https://pay-sandbox.sepay.vn/v1/checkout",base,true))
 assertTrue(allowedCheckoutNavigation(base+"payments/sepay/return",base,true))
 for(url in listOf("http://pay-sandbox.sepay.vn/","https://sepay.vn.evil.test/","file:///sdcard/test","javascript:alert(1)","https://user:pass@pay.sepay.vn/"))
   assertFalse(allowedCheckoutNavigation(url,base,true))
 }
}
