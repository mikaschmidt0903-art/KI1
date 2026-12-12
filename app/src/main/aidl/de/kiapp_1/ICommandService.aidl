package de.kiapp_1;

interface ICommandService {
    String execute(String command);
    void destroy() = 16777114;
}
