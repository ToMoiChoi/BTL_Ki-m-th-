package com.example.myapplication

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShopeeFoodTest {
    private lateinit var device: UiDevice
    private val shopeeFoodPackage = "com.deliverynow"
    private val timeout = 10000L
    private val TAG = "ShopeeFoodTest"

    @Before
    fun setUp() {
        // Add a small delay to avoid "UiAutomationService already registered"
        Thread.sleep(1000)
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        
        Log.d(TAG, "Opening ShopeeFood app")
        // Force stop to ensure clean state
        device.executeShellCommand("am force-stop $shopeeFoodPackage")
        Thread.sleep(1000)
        
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = context.packageManager.getLaunchIntentForPackage(shopeeFoodPackage)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            Log.d(TAG, "Launch intent is null, using shell command")
            device.executeShellCommand("am start -n $shopeeFoodPackage/foody.vn.deliverynow.SplashActivity")
        }

        // Đợi chính xác package của ShopeeFood xuất hiện
        val isAppOpened = device.wait(Until.hasObject(By.pkg(shopeeFoodPackage).depth(0)), 15000)
        if (!isAppOpened) {
            Log.e(TAG, "App failed to open, current package: ${device.currentPackageName}")
            // Thử nhấn Home và mở lại một lần nữa nếu thất bại
            device.pressHome()
            device.executeShellCommand("am start -n $shopeeFoodPackage/foody.vn.deliverynow.SplashActivity")
            device.wait(Until.hasObject(By.pkg(shopeeFoodPackage).depth(0)), 10000)
        }
        
        Thread.sleep(5000) // Đợi thêm để app load xong hoàn toàn
        dismissPopups()
        
        // Chỉ đổi vị trí nếu đang ở trong app ShopeeFood
        if (device.currentPackageName == shopeeFoodPackage) {
            checkAndSetLocation()
        } else {
            Log.e(TAG, "Not in ShopeeFood app, skipping location check. Current: ${device.currentPackageName}")
        }
    }

    private fun checkAndSetLocation() {
        Log.d(TAG, "Checking current location")
        val targetAddress = "71 Nguyễn Chính, Phường Tân Mai, Hà Nội"
        
        // Check if we are already at the target location on the home screen
        val alreadyAtTarget = device.hasObject(By.textContains("71 Nguyễn Chính"))
        if (alreadyAtTarget) {
            Log.d(TAG, "Already at target location")
            return
        }

        // Find address element or "Try Different Location" button
        // Coordinates for address bar are typically at the top [0,60][1344,285]
        val addressText = device.findObject(By.textContains("Mountain View"))
                         ?: device.findObject(By.textContains("Google Building"))
                         ?: device.findObject(By.textContains("Deliver To"))
                         ?: device.findObject(By.text("Try Different Location"))
                         ?: device.findObject(By.text("Thử vị trí khác"))

        if (addressText != null || device.currentPackageName == shopeeFoodPackage) {
            Log.d(TAG, "Attempting to change location")
            
            if (addressText != null) {
                Log.d(TAG, "Found address element: ${addressText.text}. Clicking it")
                if (addressText.isClickable) {
                    addressText.click()
                } else {
                    addressText.parent?.click() ?: addressText.click()
                }
            } else {
                Log.d(TAG, "Address bar not found by text, using fallback click at top (672, 150)")
                device.click(672, 150)
            }
            
            // Wait for search input in location screen
            val searchInput = device.wait(Until.findObject(By.clazz("android.widget.EditText").hintContains("location")), 10000)
                              ?: device.wait(Until.findObject(By.clazz("android.widget.EditText")), 5000)
            
            if (searchInput != null) {
                // Ưu tiên chọn địa chỉ "Home" nếu có sẵn trong danh sách Saved Address
                val homeAddress = device.findObject(By.text("Home"))
                if (homeAddress != null) {
                    Log.d(TAG, "Found 'Home' address in saved list, clicking it")
                    if (homeAddress.isClickable) {
                        homeAddress.click()
                    } else {
                        homeAddress.parent?.click() ?: homeAddress.click()
                    }
                } else {
                    Log.d(TAG, "Clicking search input before typing")
                    searchInput.click()
                    Thread.sleep(1000)
                    
                    Log.d(TAG, "Entering address: $targetAddress")
                    searchInput.text = targetAddress
                    
                    val suggestion = device.wait(Until.findObject(By.textContains("71 Nguyễn Chính")), 10000)
                    if (suggestion != null) {
                        Log.d(TAG, "Clicking suggestion: ${suggestion.text}")
                        if (suggestion.isClickable) {
                            suggestion.click()
                        } else {
                            suggestion.parent?.click() ?: suggestion.click()
                        }
                    }
                }
                
                // Đợi quay về màn hình chính và kiểm tra kết quả
                val returnedHome = device.wait(Until.hasObject(By.textContains("71 Nguyễn Chính")), 15000)
                                  || device.wait(Until.hasObject(By.textContains("Restaurants, food and drinks")), 5000)
                                  || device.wait(Until.hasObject(By.textContains("Home")), 5000)
                
                if (returnedHome) {
                    Log.d(TAG, "Successfully set location and returned home")
                    Thread.sleep(2000)
                    dismissPopups()
                } else {
                    Log.d(TAG, "Failed to return home automatically, pressing back")
                    device.pressBack()
                }
            } else {
                Log.d(TAG, "Location search input not found")
                device.pressBack()
            }
        } else {
            Log.d(TAG, "Address bar not found and not in ShopeeFood")
        }
    }

    private fun dismissPopups() {
        Log.d(TAG, "Checking for popups")
        
        // Loop to handle multiple stacked popups
        repeat(3) {
            val closeBtn = device.findObject(By.res("com.deliverynow:id/iv_close")) 
                            ?: device.findObject(By.res("com.deliverynow:id/btn_close"))
                            ?: device.findObject(By.res("com.deliverynow:id/ivClose"))
                            ?: device.findObject(By.res("com.deliverynow:id/image_view_close"))
                            ?: device.findObject(By.descContains("Close"))
                            ?: device.findObject(By.descContains("Đóng"))
                            ?: device.findObject(By.descContains("close"))
            
            if (closeBtn != null) {
                Log.d(TAG, "Popup detected, clicking close button")
                closeBtn.click()
                device.waitForIdle()
                Thread.sleep(1000)
            } else if (device.hasObject(By.textContains("ĐẶT NGAY")) || 
                       device.hasObject(By.textContains("DEAL CÚ ĐÊM")) ||
                       device.hasObject(By.textContains("MUA NGAY"))) {
                
                Log.d(TAG, "Promo detected, clicking close button at fallback coordinates [1128,819][1203,894]")
                // Click center of [1128,819][1203,894] -> (1165, 856)
                device.click(1165, 856)
                device.waitForIdle()
                Thread.sleep(1000)
                
                // Final fallback if coordinates click didn't work
                if (device.hasObject(By.textContains("ĐẶT NGAY"))) {
                    Log.d(TAG, "Promo still visible, pressing Back")
                    device.pressBack()
                    device.waitForIdle()
                    Thread.sleep(1000)
                }
            } else {
                // No more popups detected
                return@repeat
            }
        }

        // Tương tự cho các loại alert khác
        val okBtn = device.findObject(By.res("com.deliverynow:id/btn_1").text("OK")) 
                    ?: device.findObject(By.text("OK"))
                    ?: device.findObject(By.text("Đồng ý"))
        
        if (okBtn != null) {
            Log.d(TAG, "Dismissing alert/dialog")
            okBtn.click()
            device.waitForIdle()
        }
        
        // Màn hình Login (nếu lỡ bị văng ra)
        if (device.hasObject(By.textContains("Log In")) || device.hasObject(By.textContains("Đăng nhập"))) {
            Log.d(TAG, "Backing out of login screen")
            device.pressBack()
        }
    }

    private fun ensureHomeTab() {
        Log.d(TAG, "Ensuring Home tab is selected")
        val homeIcon = device.findObject(By.text("Home")) 
                        ?: device.findObject(By.desc("Home"))
                        ?: device.findObject(By.text("Trang chủ"))

        if (homeIcon != null) {
            homeIcon.click()
        } else {
            // Click bottom left area if not found by text/desc
            device.click(150, device.displayHeight - 100)
        }
        device.waitForIdle()
    }

    /**
     * Helper để mở thanh tìm kiếm từ màn hình chính
     */
    private fun openSearch() {
        Log.d(TAG, "Attempting to open search bar")
        ensureHomeTab()
        dismissPopups()
        // Nếu đã thấy EditText thì có thể đã ở màn hình tìm kiếm
        val searchInput = device.findObject(By.clazz("android.widget.EditText"))
        if (searchInput != null) {
            Log.d(TAG, "Found EditText, clicking it")
            searchInput.click()
        } else {
            val searchBar = device.wait(Until.findObject(By.textContains("Restaurants, food and drinks")), 5000)
                            ?: device.findObject(By.textContains("Tìm kiếm"))
                            
            if (searchBar == null) {
                Log.d(TAG, "Search bar not found by text, using fallback click at (center, 375)")
                device.click(device.displayWidth / 2, 375)
            } else {
                Log.d(TAG, "Found search bar: ${searchBar.text}")
                searchBar.click()
            }
        }

        // Đợi ô nhập liệu xuất hiện
        val appeared = device.wait(Until.hasObject(By.clazz("android.widget.EditText")), timeout)
        if (!appeared) {
            Log.d(TAG, "EditText didn't appear after click, trying one more click")
            device.click(device.displayWidth / 2, 375)
            device.wait(Until.hasObject(By.clazz("android.widget.EditText")), timeout)
        }
    }



    @Test
    fun testTK_03_Update_Gender() {
        Log.d(TAG, "Starting test: Update Gender")
        navigateToUserInformation()

        Log.d(TAG, "Step 1: Clicking Gender item at [24,1062][1320,1209]")
        device.click(672, 1135) // Vị trí giữa Họ tên và Ngày sinh
        Thread.sleep(2000)

        Log.d(TAG, "Step 2: Selecting Gender (Nam/Nữ)")
        val maleOption = device.findObject(By.text("Male")) 
                         ?: device.findObject(By.text("Nam"))
        
        if (maleOption != null) {
            maleOption.click()
        } else {
            Log.d(TAG, "Male option not found, clicking fallback (672, 1500)")
            device.click(672, 1500)
        }
        Thread.sleep(1000)

        Log.d(TAG, "Step 3: Clicking Save/Confirm")
        val saveBtn = device.findObject(By.text("Save")) 
                      ?: device.findObject(By.text("Lưu"))
                      ?: device.findObject(By.text("OK"))
        
        if (saveBtn != null) {
            saveBtn.click()
        } else {
            Log.d(TAG, "Save button not found, clicking bottom area (672, 2820)")
            device.click(672, 2820)
        }
        
        Log.d(TAG, "Waiting 5 seconds for update")
        Thread.sleep(5000)
        Log.d(TAG, "Gender update process completed")
    }

    @Test
    fun testTK_05_Checkout_Process() {
        openSearch()
        
        val searchInput = device.wait(Until.findObject(By.clazz("android.widget.EditText")), timeout)
        searchInput?.text = "Bún chả"
        device.pressEnter()
        device.waitForIdle()
        Thread.sleep(2000)

        Log.d(TAG, "Step 1: Clicking filter icon at [1260,486][1308,534]")
        device.click(1284, 510) 
        Thread.sleep(1000)

        Log.d(TAG, "Step 2: Selecting a filter at [923,1038][1136,1080]")
        device.click(1029, 1059) 
        Thread.sleep(1000)

        Log.d(TAG, "Step 3: Clicking Apply/Next at [1014,2778][1308,2886]")
        device.click(1161, 2832) 
        Thread.sleep(2000)

        Log.d(TAG, "Step 4: Selecting item/restaurant at [270,645][1296,693]")
        device.click(783, 669) 
        
        Log.d(TAG, "Waiting 5 seconds for item page to load")
        Thread.sleep(5000)

        Log.d(TAG, "Step 5: Clicking Add/Plus buttons to select food")
        // Click into the kind of food [1257,1642][1287,1646]
        device.click(1272, 1644) 
        Thread.sleep(1000)
        // Click into the kind of food [1257,1762][1287,1766]
        device.click(1272, 1764) 
        Thread.sleep(1000)

        Log.d(TAG, "Step 6: Clicking Checkout/View Cart at [448,2817][897,2865]")
        device.click(672, 2841) 
        
        Log.d(TAG, "Waiting 2 seconds for checkout screen")
        Thread.sleep(5000)

        Log.d(TAG, "Step 7: Clicking Place Order at [960,2781][1320,2901]")
        device.click(1140, 2841) 
        Thread.sleep(5000)
        Log.d(TAG, "Step 7: Clicking Place Order at [960,2781][1320,2901]")
        device.click(1140, 2841)
        Thread.sleep(5000)

        Log.d(TAG, "Step 8: Final Confirmation - Clicking Edit at [24,2764][1320,2896]")
        device.click(300, 2830)
        Log.d(TAG, "Step 8: Final Confirmation - Clicking Edit at [24,2764][1320,2896]")
        device.click(300, 2830)

        Log.d(TAG, "Checkout process completed")
    }

    private fun navigateToMeTab() {
        Log.d(TAG, "Navigating to Me tab")
        val meIcon = device.findObject(By.text("Me")) 
                      ?: device.findObject(By.desc("Me"))
                      ?: device.findObject(By.text("Tôi"))
        if (meIcon != null) {
            meIcon.click()
        } else {
            device.click(device.displayWidth - 150, device.displayHeight - 100)
        }
        device.waitForIdle()
    }

    private fun navigateToUserInformation() {
        Log.d(TAG, "Opening User Information via Profile section")
        navigateToMeTab()
        dismissPopups()
        
        // Click the top profile/user info area [0,285][1344,465]
        device.click(672, 375)
        device.waitForIdle()
    }

    @Test
    fun testTK_06_Update_Birthday() {
        Log.d(TAG, "Starting test: Update Birthday to 20/09/2003")
        navigateToUserInformation()

        Log.d(TAG, "Step 1: Clicking Date of Birth item at [24,1282][1320,1429]")
        device.click(672, 1355) // Center of [24,1282][1320,1429]
        Thread.sleep(2000)

        Log.d(TAG, "Step 2: Clicking year/date selector at [281,1105][425,1249]")
        device.click(353, 1177) // Center of [281,1105][425,1249]
        Thread.sleep(1000)

        Log.d(TAG, "Step 3: Clicking input mode button at [24,1429][1320,1573]")
        device.click(672, 1501) // Center of [24,1429][1320,1573]
        
        Log.d(TAG, "Step 4: Typing birthday 20/09/2003 into [45,460][1179,517]")
        // Use coordinates to click the text field first
        device.click(612, 488) // Center of [45,460][1179,517]
        Thread.sleep(500)
        
        // Enter text 20/09/2003
        device.executeShellCommand("input text 20/09/2003")
        Thread.sleep(1000)

        Log.d(TAG, "Step 5: Clicking Save/Confirm at [72,2757][1272,2889]")
        device.click(672, 2823) // Center of [72,2757][1272,2889]
        
        Log.d(TAG, "Waiting 5 seconds for update to process")
        Thread.sleep(5000)
        
        Log.d(TAG, "Birthday update process completed")
    }

    @Test
    fun testTK_04_Update_Name() {
        Log.d(TAG, "Starting test: Update Name to Quang")
        navigateToUserInformation()
        device.click(280, 400)
        Log.d(TAG, "Step 1: Clicking Name item at [24,841][1320,988]")
        // Coordinates for "Name" row from first screenshot/previous analysis
        device.click(672, 914) 
        Thread.sleep(2000)

        Log.d(TAG, "Step 2: Clearing and entering new name: Quang")
        val nameInput = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 5000)
        if (nameInput != null) {
            nameInput.click()
            Thread.sleep(1000)
            // Clear existing text and type "Quang"
            nameInput.text = "" 
            nameInput.text = "Quang"
        } else {
            Log.d(TAG, "Name input field not found by class, using fallback click and shell input")
            device.click(612, 255) // Fallback click in field area
            Thread.sleep(500)
            device.executeShellCommand("input keyevent 123") // Move to end
            repeat(21) { device.executeShellCommand("input keyevent 67") } // Backspace
            device.executeShellCommand("input text Quang")
        }
        Thread.sleep(1000)

        Log.d(TAG, "Step 3: Clicking Save button")
        // Based on Image 3, the Save button is a large orange button
        val saveBtn = device.findObject(By.text("Save")) 
                      ?: device.findObject(By.desc("Save"))
                      ?: device.findObject(By.text("Lưu"))
        
        if (saveBtn != null) {
            saveBtn.click()
        } else {
            Log.d(TAG, "Save button not found by text, using fallback click at center of Save area")
            // In Image 3, Save is below the input field
            device.click(672, 410) 
        }
        
        Log.d(TAG, "Waiting 5 seconds for update to complete")
        Thread.sleep(5000)
        
        Log.d(TAG, "Name update process completed")
    }
}
