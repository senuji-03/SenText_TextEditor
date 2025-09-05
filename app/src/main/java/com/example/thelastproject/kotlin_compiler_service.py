#!/usr/bin/env python3
"""
Kotlin Compiler Service for Android Code Editor
Listens on port 8888 for compilation requests from Android app
"""

import socket
import subprocess
import os
import tempfile
import threading
import sys
from datetime import datetime

class KotlinCompilerService:
    def __init__(self, port=8888):
        self.port = port
        self.running = False
        
    def log(self, message):
        """Simple logging with timestamp"""
        timestamp = datetime.now().strftime("%H:%M:%S")
        print(f"[{timestamp}] {message}")
        
    def start(self):
        """Start the compiler service"""
        self.running = True
        
        # Check if Kotlin compiler is available
        if not self.check_kotlin_installation():
            self.log("ERROR: Kotlin compiler not found! Please install kotlinc first.")
            return
            
        try:
            server_socket = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            server_socket.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            server_socket.bind(('0.0.0.0', self.port))
            server_socket.listen(5)
            
            self.log(f"✅ Kotlin Compiler Service started successfully!")
            self.log(f"🌐 Listening on all interfaces, port {self.port}")
            self.log(f"📱 Connect your Android app to this computer's IP address")
            self.log("⏳ Waiting for connections...")
            self.log("📝 Press Ctrl+C to stop the service")
            
            while self.running:
                try:
                    client_socket, address = server_socket.accept()
                    self.log(f"📲 New connection from {address[0]}:{address[1]}")
                    
                    # Handle each client in a separate thread
                    thread = threading.Thread(
                        target=self.handle_client, 
                        args=(client_socket, address)
                    )
                    thread.daemon = True
                    thread.start()
                    
                except Exception as e:
                    if self.running:  # Only log if we're supposed to be running
                        self.log(f"❌ Error accepting connection: {e}")
                        
        except Exception as e:
            self.log(f"❌ Failed to start service: {e}")
        finally:
            try:
                server_socket.close()
            except:
                pass
            self.log("🛑 Service stopped")
    
    def check_kotlin_installation(self):
        """Check if Kotlin compiler is installed and accessible"""
        try:
            result = subprocess.run(['kotlinc', '-version'], 
                                  capture_output=True, text=True, timeout=10)
            if result.returncode == 0:
                version_info = result.stderr.strip() or result.stdout.strip()
                self.log(f"✅ Found Kotlin compiler: {version_info}")
                return True
            else:
                return False
        except FileNotFoundError:
            return False
        except subprocess.TimeoutExpired:
            return False
        except Exception:
            return False
    
    def handle_client(self, client_socket, address):
        """Handle individual client connections"""
        try:
            # Receive request with timeout
            client_socket.settimeout(30.0)  # 30 second timeout
            request = client_socket.recv(8192).decode('utf-8')
            
            self.log(f"📝 Received compilation request from {address[0]}")
            
            if request.startswith('COMPILE|'):
                response = self.compile_kotlin(request, address[0])
            else:
                response = "ERROR: Invalid request format\nEND_RESPONSE\n"
                self.log(f"❌ Invalid request format from {address[0]}")
            
            # Send response
            client_socket.send(response.encode('utf-8'))
            
        except socket.timeout:
            error_response = "ERROR: Request timeout\nEND_RESPONSE\n"
            client_socket.send(error_response.encode('utf-8'))
            self.log(f"⏰ Request timeout from {address[0]}")
            
        except Exception as e:
            error_response = f"ERROR: {str(e)}\nEND_RESPONSE\n"
            try:
                client_socket.send(error_response.encode('utf-8'))
            except:
                pass
            self.log(f"❌ Error handling client {address[0]}: {e}")
            
        finally:
            try:
                client_socket.close()
            except:
                pass
            self.log(f"🔌 Connection closed: {address[0]}")
    
    def compile_kotlin(self, request, client_ip):
        """Compile Kotlin code and return result"""
        try:
            # Parse request: COMPILE|filename|code_length|code
            parts = request.split('|', 3)
            if len(parts) != 4:
                return "ERROR: Invalid request format\nEND_RESPONSE\n"
            
            _, filename, code_length_str, code = parts
            
            # Validate code length
            try:
                expected_length = int(code_length_str)
                actual_length = len(code.encode('utf-8'))
                if abs(actual_length - expected_length) > 10:  # Allow small difference for encoding
                    self.log(f"⚠️  Code length mismatch: expected {expected_length}, got {actual_length}")
            except ValueError:
                pass  # Continue anyway if length parsing fails
            
            # Create temporary file
            temp_dir = tempfile.mkdtemp(prefix='kotlin_compile_')
            temp_file = os.path.join(temp_dir, f"temp_{filename}")
            
            # Ensure .kt extension
            if not temp_file.endswith('.kt'):
                temp_file += '.kt'
            
            # Write code to temp file
            with open(temp_file, 'w', encoding='utf-8') as f:
                f.write(code)
            
            self.log(f"🔨 Compiling {filename} for {client_ip}...")
            
            # Compile with kotlinc
            jar_file = temp_file.replace('.kt', '.jar')
            
            compile_command = [
                'kotlinc', 
                temp_file, 
                '-include-runtime', 
                '-d', 
                jar_file
            ]
            
            result = subprocess.run(
                compile_command,
                capture_output=True,
                text=True,
                timeout=60,  # 60 second timeout for compilation
                cwd=temp_dir
            )
            
            # Clean up temp files
            try:
                if os.path.exists(temp_file):
                    os.unlink(temp_file)
                if os.path.exists(jar_file):
                    os.unlink(jar_file)
                os.rmdir(temp_dir)
            except:
                pass  # Don't fail if cleanup fails
            
            if result.returncode == 0:
                self.log(f"✅ Compilation successful for {client_ip}")
                return f"SUCCESS\nCompilation successful ✅\nGenerated: {os.path.basename(jar_file)}\nEND_RESPONSE\n"
            else:
                error_output = result.stderr.strip()
                if not error_output:
                    error_output = result.stdout.strip()
                if not error_output:
                    error_output = "Unknown compilation error"
                
                self.log(f"❌ Compilation failed for {client_ip}: {error_output[:100]}...")
                
                # Try to extract line number for better error reporting
                formatted_error = self.format_error_message(error_output, filename)
                return f"ERROR: {formatted_error}\nEND_RESPONSE\n"
                
        except subprocess.TimeoutExpired:
            self.log(f"⏰ Compilation timeout for {client_ip}")
            return "ERROR: Compilation timeout (code too complex or infinite loop)\nEND_RESPONSE\n"
            
        except Exception as e:
            self.log(f"❌ Compilation error for {client_ip}: {e}")
            return f"ERROR: Internal compiler error: {str(e)}\nEND_RESPONSE\n"
    
    def format_error_message(self, error_output, filename):
        """Format error message to be more readable"""
        try:
            # Replace temp file path with actual filename
            if "temp_" in error_output:
                error_output = error_output.replace(f"temp_{filename}", filename)
            
            # Extract the most relevant error line
            lines = error_output.split('\n')
            relevant_lines = []
            
            for line in lines:
                if any(keyword in line.lower() for keyword in ['error', 'exception', 'failed']):
                    relevant_lines.append(line.strip())
            
            if relevant_lines:
                return relevant_lines[0]
            elif lines:
                return lines[0].strip()
            else:
                return error_output
                
        except:
            return error_output
    
    def stop(self):
        """Stop the service"""
        self.running = False

def main():
    """Main function"""
    print("🚀 Starting Kotlin Compiler Service...")
    print("📋 Make sure you have:")
    print("   - Kotlin compiler (kotlinc) installed")
    print("   - Python 3.6+ running")
    print("   - Firewall allowing port 8888")
    print("   - Android device on same network")
    print()
    
    service = KotlinCompilerService()
    
    try:
        service.start()
    except KeyboardInterrupt:
        print("\n🛑 Stopping service...")
        service.stop()
    except Exception as e:
        print(f"❌ Service error: {e}")

if __name__ == "__main__":
    main()